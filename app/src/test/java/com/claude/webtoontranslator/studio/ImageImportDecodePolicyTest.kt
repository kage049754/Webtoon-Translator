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

    @Test
    fun fastModeUsesSmallerDecodeBudgetThanFullMode() {
        assertEquals(
            ImageImportDecodePolicy.DecodeLimits(3072, 9_000_000L),
            ImageImportDecodePolicy.limitsFor("fast", isLowRamDevice = false)
        )
        assertEquals(
            ImageImportDecodePolicy.DecodeLimits(4096, 16_000_000L),
            ImageImportDecodePolicy.limitsFor("full", isLowRamDevice = false)
        )
    }

    @Test
    fun lowRamDeviceReceivesTighterDecodeBudgets() {
        assertEquals(
            ImageImportDecodePolicy.DecodeLimits(2400, 6_000_000L),
            ImageImportDecodePolicy.limitsFor("fast", isLowRamDevice = true)
        )
        assertEquals(
            ImageImportDecodePolicy.DecodeLimits(3072, 9_000_000L),
            ImageImportDecodePolicy.limitsFor("full", isLowRamDevice = true)
        )
    }

    @Test
    fun commonPhonePageDoesNotGetSampledOnLowRamFastMode() {
        assertEquals(
            1,
            ImageImportDecodePolicy.inSampleSize(
                width = 1080,
                height = 2400,
                performanceMode = "fast",
                isLowRamDevice = true
            )
        )
    }

    @Test
    fun oversizedFastImportUsesLowerPixelCount() {
        assertEquals(
            4,
            ImageImportDecodePolicy.inSampleSize(
                width = 8000,
                height = 6000,
                performanceMode = "fast",
                isLowRamDevice = false
            )
        )
        assertEquals(
            8,
            ImageImportDecodePolicy.inSampleSize(
                width = 8000,
                height = 6000,
                performanceMode = "fast",
                isLowRamDevice = true
            )
        )
    }

    @Test
    fun fullModeOnLowRamDeviceRemainsHigherResolutionThanFastMode() {
        assertEquals(
            4,
            ImageImportDecodePolicy.inSampleSize(
                width = 10000,
                height = 6000,
                performanceMode = "full",
                isLowRamDevice = true
            )
        )
        assertEquals(
            8,
            ImageImportDecodePolicy.inSampleSize(
                width = 10000,
                height = 6000,
                performanceMode = "fast",
                isLowRamDevice = true
            )
        )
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
