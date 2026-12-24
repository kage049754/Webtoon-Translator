package com.claude.webtoontranslator.service

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BackgroundPatchPolicyTest {
    @Test fun uniformBubbleRingAllowsAnOpaqueReplacementPatch() {
        val color = 0xFFFAF8F4.toInt()
        val confidence = BackgroundPatchPolicy.confidence(List(12) { color }, color)
        assertEquals(1f, confidence, 0.001f)
        assertEquals(0.96f, BackgroundPatchPolicy.opacity(confidence), 0.001f)
    }

    @Test fun texturedArtworkUsesTransparentFallback() {
        val samples = listOf(
            0xFF000000.toInt(), 0xFFFFFFFF.toInt(), 0xFFFF0000.toInt(), 0xFF0000FF.toInt(),
            0xFF00FF00.toInt(), 0xFFFFFF00.toInt(), 0xFF00FFFF.toInt(), 0xFFFF00FF.toInt()
        )
        val confidence = BackgroundPatchPolicy.confidence(samples, 0xFF808080.toInt())
        assertTrue(confidence < 0.55f)
        assertEquals(0f, BackgroundPatchPolicy.opacity(confidence), 0.001f)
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
}
