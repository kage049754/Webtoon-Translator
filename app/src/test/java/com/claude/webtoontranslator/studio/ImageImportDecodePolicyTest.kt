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
    fun panoramaIsSampledByPixelBudgetWithoutExcessiveExtraReduction() {
        assertEquals(2, ImageImportDecodePolicy.inSampleSize(20000, 1000))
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
    fun fastModePreservesTallWebtoonLetteringWhenPixelBudgetAllows() {
        assertEquals(
            1,
            ImageImportDecodePolicy.inSampleSize(
                width = 1080,
                height = 8000,
                performanceMode = "fast",
                isLowRamDevice = false
            )
        )
    }

    @Test
    fun veryTallPageUsesPixelBudgetInsteadOfLongEdgeToSelectDecodeScale() {
        assertEquals(
            2,
            ImageImportDecodePolicy.inSampleSize(
                width = 1080,
                height = 30000,
                performanceMode = "fast",
                isLowRamDevice = false
            )
        )
    }

    @Test
    fun lowRamFastModePreservesBoundsWithinItsSmallerPixelBudget() {
        assertEquals(
            2,
            ImageImportDecodePolicy.inSampleSize(
                width = 1080,
                height = 8000,
                performanceMode = "fast",
                isLowRamDevice = true
            )
        )
    }

    @Test
    fun standardLandscapeStillHonorsBothEdgeAndPixelCaps() {
        assertEquals(
            4,
            ImageImportDecodePolicy.inSampleSize(
                width = 8000,
                height = 6000,
                performanceMode = "fast",
                isLowRamDevice = false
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
