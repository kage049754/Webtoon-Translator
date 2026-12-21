package com.claude.webtoontranslator.studio

/**
 * Limits imported page previews to a bounded decoded bitmap size before allocation.
 * The source image is never copied to app storage; this policy only controls
 * the in-memory BitmapFactory decode.
 */
internal object ImageImportDecodePolicy {
    const val MAX_EDGE_PIXELS = 4_096
    const val MAX_BITMAP_PIXELS = 16_000_000L

    const val FAST_MAX_EDGE_PIXELS = 3_072
    const val FAST_MAX_BITMAP_PIXELS = 9_000_000L

    const val LOW_RAM_FULL_MAX_EDGE_PIXELS = 3_072
    const val LOW_RAM_FULL_MAX_BITMAP_PIXELS = 9_000_000L

    const val LOW_RAM_FAST_MAX_EDGE_PIXELS = 1_920
    const val LOW_RAM_FAST_MAX_BITMAP_PIXELS = 4_000_000L

    internal data class DecodeLimits(
        val maxEdgePixels: Int,
        val maxBitmapPixels: Long
    )

    fun limitsFor(
        performanceMode: String,
        isLowRamDevice: Boolean
    ): DecodeLimits = when {
        isLowRamDevice && performanceMode == "fast" -> DecodeLimits(
            LOW_RAM_FAST_MAX_EDGE_PIXELS,
            LOW_RAM_FAST_MAX_BITMAP_PIXELS
        )
        isLowRamDevice -> DecodeLimits(
            LOW_RAM_FULL_MAX_EDGE_PIXELS,
            LOW_RAM_FULL_MAX_BITMAP_PIXELS
        )
        performanceMode == "fast" -> DecodeLimits(
            FAST_MAX_EDGE_PIXELS,
            FAST_MAX_BITMAP_PIXELS
        )
        else -> DecodeLimits(MAX_EDGE_PIXELS, MAX_BITMAP_PIXELS)
    }

    fun inSampleSize(
        width: Int,
        height: Int,
        performanceMode: String = "full",
        isLowRamDevice: Boolean = false,
        maxEdgePixels: Int = limitsFor(performanceMode, isLowRamDevice).maxEdgePixels,
        maxBitmapPixels: Long = limitsFor(performanceMode, isLowRamDevice).maxBitmapPixels
    ): Int {
        require(width > 0 && height > 0) { "Image dimensions must be positive" }
        require(maxEdgePixels > 0 && maxBitmapPixels > 0L) { "Decode limits must be positive" }

        var sampleSize = 1
        while (
            width.toLong() / sampleSize > maxEdgePixels ||
            height.toLong() / sampleSize > maxEdgePixels ||
            (width.toLong() / sampleSize) * (height.toLong() / sampleSize) > maxBitmapPixels
        ) {
            require(sampleSize <= (1 shl 29)) { "Image dimensions exceed supported decode limits" }
            sampleSize *= 2
        }
        return sampleSize
    }
}
