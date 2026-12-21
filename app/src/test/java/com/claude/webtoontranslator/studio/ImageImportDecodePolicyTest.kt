package com.claude.webtoontranslator.studio

import org.junit.Assert.assertEquals
import org.junit.Test

class ImageImportDecodePolicyTest {
    @Test
    fun smallPageUsesFullResolution() {
        assertEquals(1, ImageImportDecodePolicy.inSampleSize(1080, 1920))
    }

    @Test
    fun largePageIsSampledToFitPixelAndEdgeLimits() {
        assertEquals(2, ImageImportDecodePolicy.inSampleSize(8000, 6000))
    }

    @Test
    fun veryLargePageUsesHigherSampleSize() {
        assertEquals(4, ImageImportDecodePolicy.inSampleSize(16000, 9000))
    }

    @Test
    fun panoramaIsSampledByItsLongestEdge() {
        assertEquals(8, ImageImportDecodePolicy.inSampleSize(20000, 1000))
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsInvalidImageDimensions() {
        ImageImportDecodePolicy.inSampleSize(0, 100)
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsInvalidDecodeLimits() {
        ImageImportDecodePolicy.inSampleSize(100, 100, maxBitmapPixels = 0)
    }
}
