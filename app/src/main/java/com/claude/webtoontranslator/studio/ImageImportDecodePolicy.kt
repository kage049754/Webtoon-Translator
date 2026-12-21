package com.claude.webtoontranslator.studio

/**
 * Bounds in-memory page decoding before BitmapFactory allocates the bitmap.
 * Long comic strips are bounded by pixel count, not their long dimension, so
 * the OCR tiler can preserve their lettering scale.
 */
internal object ImageImportDecodePolicy {
    const val MAX_EDGE_PIXELS = 4_096
    const val MAX_BITMAP_PIXELS = 16_000_000L
    const val FAST_MAX_EDGE_PIXELS = 3_072
    const val FAST_MAX_BITMAP_PIXELS = 9_000_000L
    const val LOW_RAM_FULL_MAX_EDGE_PIXELS = 3_072
    const val LOW_RAM_FULL_MAX_BITMAP_PIXELS = 9_000_000L
    const val LOW_RAM_FAST_MAX_EDGE_PIXELS = 2_400
    const val LOW_RAM_FAST_MAX_BITMAP_PIXELS = 6_000_000L
    const val LONG_PAGE_ASPECT_RATIO = 2.0

    internal data class DecodeLimits(
        val maxEdgePixels: Int,
        val maxBitmapPixels: Long
    )

    fun limitsFor(performanceMode: String, isLowRamDevice: Boolean): DecodeLimits = when {
        isLowRamDevice && performanceMode == "fast" ->
            DecodeLimits(LOW_RAM_FAST_MAX_EDGE_PIXELS, LOW_RAM_FAST_MAX_BITMAP_PIXELS)
        isLowRamDevice ->
            DecodeLimits(LOW_RAM_FULL_MAX_EDGE_PIXELS, LOW_RAM_FULL_MAX_BITMAP_PIXELS)
        performanceMode == "fast" ->
            DecodeLimits(FAST_MAX_EDGE_PIXELS, FAST_MAX_BITMAP_PIXELS)
        else ->
            DecodeLimits(MAX_EDGE_PIXELS, MAX_BITMAP_PIXELS)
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

        val shortestEdge = minOf(width, height)
        val longestEdge = maxOf(width, height)
        val isLongComicPage =
            longestEdge.toDouble() / shortestEdge.toDouble() >= LONG_PAGE_ASPECT_RATIO

        var sampleSize = 1
        while (
            (if (isLongComicPage) {
                shortestEdge.toLong() / sampleSize > maxEdgePixels
            } else {
                width.toLong() / sampleSize > maxEdgePixels ||
                    height.toLong() / sampleSize > maxEdgePixels
            }) ||
            (width.toLong() / sampleSize) * (height.toLong() / sampleSize) > maxBitmapPixels
        ) {
            require(sampleSize <= (1 shl 29)) { "Image dimensions exceed supported decode limits" }
            sampleSize *= 2
        }
        return sampleSize
    }
}
