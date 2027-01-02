package com.claude.webtoontranslator.service

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BackgroundPatchPolicyTest {
    private fun samples(
        horizontal: Boolean,
        colorAt: (Float) -> Int
    ): List<BackgroundPatchPolicy.PixelSample> = buildList {
        for (step in 0..4) {
            val position = step / 4f
            val start = if (horizontal) colorAt(position) else colorAt(0f)
            val end = if (horizontal) colorAt(position) else colorAt(1f)
            add(BackgroundPatchPolicy.PixelSample(position, 0f, start))
            add(BackgroundPatchPolicy.PixelSample(position, 1f, end))
            val sideColor = if (horizontal) colorAt(0f) else colorAt(position)
            val oppositeSideColor = if (horizontal) colorAt(1f) else colorAt(position)
            add(BackgroundPatchPolicy.PixelSample(0f, position, sideColor))
            add(BackgroundPatchPolicy.PixelSample(1f, position, oppositeSideColor))
        }
    }

    private fun gray(value: Int): Int =
        0xFF000000.toInt() or (value shl 16) or (value shl 8) or value

    @Test fun uniformBubbleRingAllowsAnOpaqueReplacementPatch() {
        val color = gray(245)
        val estimate = BackgroundPatchPolicy.estimate(samples(false) { color })
        assertEquals(1f, estimate.confidence, 0.001f)
        assertEquals(color, estimate.startColor)
        assertEquals(color, estimate.endColor)
        assertEquals(0.96f, BackgroundPatchPolicy.opacity(estimate.confidence), 0.001f)
    }

    @Test fun reconstructsSmoothVerticalGradient() {
        val estimate = BackgroundPatchPolicy.estimate(samples(false) { position ->
            gray((40 + position * 160f).toInt())
        })
        assertTrue(estimate.confidence > 0.95f)
        assertTrue(!estimate.horizontal)
        assertTrue((estimate.endColor and 0xFF) > (estimate.startColor and 0xFF))
    }

    @Test fun reconstructsSmoothHorizontalGradient() {
        val estimate = BackgroundPatchPolicy.estimate(samples(true) { position ->
            gray((30 + position * 180f).toInt())
        })
        assertTrue(estimate.confidence > 0.95f)
        assertTrue(estimate.horizontal)
        assertTrue(estimate.endColor and 0xFF > estimate.startColor and 0xFF)
    }

    @Test fun texturedArtworkUsesTransparentFallback() {
        val colors = listOf(
            0xFF000000.toInt(), 0xFFFFFFFF.toInt(), 0xFFFF0000.toInt(), 0xFF0000FF.toInt(),
            0xFF00FF00.toInt(), 0xFFFFFF00.toInt(), 0xFF00FFFF.toInt(), 0xFFFF00FF.toInt()
        )
        val texture = buildList {
            for (index in 0 until 8) {
                val position = index / 7f
                add(BackgroundPatchPolicy.PixelSample(position, 0f, colors[index]))
                add(BackgroundPatchPolicy.PixelSample(position, 1f, colors[7 - index]))
                add(BackgroundPatchPolicy.PixelSample(0f, position, colors[(index + 2) % 8]))
                add(BackgroundPatchPolicy.PixelSample(1f, position, colors[(index + 5) % 8]))
            }
        }
        val confidence = BackgroundPatchPolicy.estimate(texture).confidence
        assertTrue(confidence < 0.55f)
        assertEquals(0f, BackgroundPatchPolicy.opacity(confidence), 0.001f)
    }


    @Test
    fun singleHighContrastLineArtEdgeForcesTransparentFallback() {
        val smoothRing = samples(false) { gray(245) }
        val lineArtRing = smoothRing.toMutableList().apply {
            this[3] = this[3].copy(color = 0xFF080808.toInt())
        }

        val estimate = BackgroundPatchPolicy.estimate(lineArtRing)

        assertTrue(
            "One dark edge sample must not be diluted into an opaque bubble patch",
            estimate.confidence < 0.55f
        )
        assertEquals(0f, BackgroundPatchPolicy.opacity(estimate.confidence), 0.001f)
    }

    @Test fun uncertainGradientUsesReducedPatchOpacity() {
        val samples = listOf(
            0xFFE1E1E1.toInt(), 0xFFEBEBEB.toInt(),
            0xFFF5F5F5.toInt(), 0xFFFFFFFF.toInt()
        )
        val confidence = BackgroundPatchPolicy.confidence(samples, 0xFFF0F0F0.toInt())
        assertTrue(confidence in 0.55f..0.78f)
        assertEquals(0.42f, BackgroundPatchPolicy.opacity(confidence), 0.001f)
    }

    @Test fun invalidGradientSamplesFallBackToTransparentPatch() {
        val estimate = BackgroundPatchPolicy.estimate(emptyList())
        assertEquals(0f, estimate.confidence, 0.001f)
        assertEquals(0f, BackgroundPatchPolicy.opacity(estimate.confidence), 0.001f)
    }

    @Test
    fun generatedHighFrequencyTextureNeverReceivesAnOpaquePatch() {
        val random = kotlin.random.Random(0x1A150)
        repeat(500) {
            val texture = buildList {
                for (index in 0 until 12) {
                    val position = index / 11f
                    fun color(): Int {
                        val red = random.nextInt(256)
                        val green = random.nextInt(256)
                        val blue = random.nextInt(256)
                        return 0xFF000000.toInt() or (red shl 16) or (green shl 8) or blue
                    }
                    add(BackgroundPatchPolicy.PixelSample(position, 0f, color()))
                    add(BackgroundPatchPolicy.PixelSample(position, 1f, color()))
                    add(BackgroundPatchPolicy.PixelSample(0f, position, color()))
                    add(BackgroundPatchPolicy.PixelSample(1f, position, color()))
                }
            }

            val confidence = BackgroundPatchPolicy.estimate(texture).confidence
            assertTrue("Generated textured ring $it must use transparent fallback", confidence < 0.55f)
            assertEquals(0f, BackgroundPatchPolicy.opacity(confidence), 0.001f)
        }
    }
}
