package com.claude.webtoontranslator.ocr

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class OcrBitmapScalePolicyTest {
    @Test
    fun doesNotUpscaleImagesUnderModeLimit() {
        assertNull(OcrBitmapScalePolicy.forDimensions(1080, 1920, "fast"))
        assertNull(OcrBitmapScalePolicy.forDimensions(4_000, 8_000, "full"))
        assertNull(OcrBitmapScalePolicy.forDimensions(1080, 4_000, "fast"))
    }

    @Test
    fun fastModePreservesTallPortraitLetteringForTiledOcr() {
        assertNull(OcrBitmapScalePolicy.forDimensions(1080, 2400, "fast"))
        assertNull(OcrBitmapScalePolicy.forDimensions(1080, 8_000, "fast"))
    }

    @Test
    fun fullModeKeepsSourceResolutionWhileFastUsesFewerPixels() {
        val fast = OcrBitmapScalePolicy.forDimensions(3200, 4000, "fast")
        val full = OcrBitmapScalePolicy.forDimensions(3200, 4000, "full")

        assertEquals(1920, fast?.targetHeight)
        assertEquals(1536, fast?.targetWidth)
        assertNull(full)
    }

    @Test
    fun landscapeImagesAreScaledWithoutChangingAspectRatio() {
        val mapping = OcrBitmapScalePolicy.forDimensions(4000, 2000, "fast")

        assertEquals(3840, mapping?.targetWidth)
        assertEquals(1920, mapping?.targetHeight)
    }

    @Test
    fun restoresDetectedBoundsToSourceCoordinates() {
        val mapping = OcrBitmapScaleMapping(
            sourceWidth = 4000,
            sourceHeight = 2000,
            targetWidth = 1920,
            targetHeight = 960
        )

        assertEquals(
            OcrBitmapRect(100, 200, 1000, 1000),
            mapping.restore(OcrBitmapRect(48, 96, 480, 480))
        )
    }

    @Test
    fun expandsFractionalEdgesOutwardAndClampsToSourceBounds() {
        val mapping = OcrBitmapScaleMapping(
            sourceWidth = 1000,
            sourceHeight = 1000,
            targetWidth = 640,
            targetHeight = 640
        )

        assertEquals(
            OcrBitmapRect(0, 0, 4, 4),
            mapping.restore(OcrBitmapRect(-2, -1, 2, 2))
        )
        assertEquals(
            OcrBitmapRect(998, 998, 1000, 1000),
            mapping.restore(OcrBitmapRect(639, 639, 645, 645))
        )
    }
}
