package com.claude.webtoontranslator.studio

import kotlin.math.max

/**
 * Limits imported page previews to a bounded decoded bitmap size before allocation.
 * The source image is never copied to app storage; this policy only controls
 * the in-memory BitmapFactory decode.
 */
internal object ImageImportDecodePolicy {
    const val MAX_EDGE_PIXELS = 4096
    const val MAX_BITMAP_PIXELS = 16_000_000L

    fun inSampleSize(
        width: Int,
        height: Int,
        maxEdgePixels: Int = MAX_EDGE_PIXELS,
        maxBitmapPixels: Long = MAX_BITMAP_PIXELS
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
