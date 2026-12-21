package com.claude.webtoontranslator.ocr

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class OcrBitmapScalePolicyTest {
    @Test
    fun doesNotUpscaleImagesUnderModeLimit() {
        assertNull(OcrBitmapScalePolicy.forDimensions(1080, 1920, "fast"))
        assertNull(OcrBitmapScalePolicy.forDimensions(2048, 2560, "full"))
    }

    @Test
    fun fastModeCapsPortraitImageAt1920Pixels() {
        val mapping = OcrBitmapScalePolicy.forDimensions(1080, 2400, "fast")

        assertEquals(
            OcrBitmapScaleMapping(
                sourceWidth = 1080,
                sourceHeight = 2400,
                targetWidth = 864,
                targetHeight = 1920
            ),
            mapping
        )
    }

    @Test
    fun fullModePreservesMorePixelsThanFastMode() {
        val fast = OcrBitmapScalePolicy.forDimensions(1440, 3200, "fast")
        val full = OcrBitmapScalePolicy.forDimensions(1440, 3200, "full")

        assertEquals(1920, fast?.targetHeight)
        assertEquals(2560, full?.targetHeight)
        assertEquals(864, fast?.targetWidth)
        assertEquals(1152, full?.targetWidth)
    }

    @Test
    fun landscapeImagesAreScaledWithoutChangingAspectRatio() {
        val mapping = OcrBitmapScalePolicy.forDimensions(4000, 2000, "fast")

        assertEquals(1920, mapping?.targetWidth)
        assertEquals(960, mapping?.targetHeight)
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
            OcrBitmapRect(999, 999, 1000, 1000),
            mapping.restore(OcrBitmapRect(639, 639, 645, 645))
        )
    }
}
