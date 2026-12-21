package com.claude.webtoontranslator.ocr

import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.roundToInt

internal data class OcrBitmapRect(
    val left: Int,
    val top: Int,
    val right: Int,
    val bottom: Int
)

/** Maps OCR coordinates from a reduced working bitmap back to source pixels. */
internal data class OcrBitmapScaleMapping(
    val sourceWidth: Int,
    val sourceHeight: Int,
    val targetWidth: Int,
    val targetHeight: Int
) {
    fun restore(bounds: OcrBitmapRect): OcrBitmapRect {
        fun restoreFloor(value: Int, source: Int, target: Int): Int =
            floor(value.toDouble() * source / target)
                .toInt()
                .coerceIn(0, source)

        fun restoreCeil(value: Int, source: Int, target: Int): Int =
            ceil(value.toDouble() * source / target)
                .toInt()
                .coerceIn(0, source)

        val left = restoreFloor(bounds.left, sourceWidth, targetWidth)
        val top = restoreFloor(bounds.top, sourceHeight, targetHeight)
        val right = restoreCeil(bounds.right, sourceWidth, targetWidth)
        val bottom = restoreCeil(bounds.bottom, sourceHeight, targetHeight)

        return OcrBitmapRect(
            left = left,
            top = top,
            right = right.coerceAtLeast(left),
            bottom = bottom.coerceAtLeast(top)
        )
    }
}

/**
 * Caps only the temporary OCR working bitmap. The full-resolution source image
 * remains untouched for preview, color sampling, and correctly positioned
 * overlays. Fast mode uses fewer pixels; Full preserves more detail.
 */
internal object OcrBitmapScalePolicy {
    const val FAST_MAX_EDGE = 1_920
    const val FULL_MAX_EDGE = 2_560

    fun forDimensions(
        width: Int,
        height: Int,
        performanceMode: String
    ): OcrBitmapScaleMapping? {
        require(width > 0 && height > 0) { "OCR image dimensions must be positive" }

        val maxEdge = if (performanceMode == "fast") FAST_MAX_EDGE else FULL_MAX_EDGE
        val longestEdge = maxOf(width, height)
        if (longestEdge <= maxEdge) return null

        val scale = maxEdge.toDouble() / longestEdge.toDouble()
        val targetWidth = (width * scale).roundToInt().coerceIn(1, maxEdge)
        val targetHeight = (height * scale).roundToInt().coerceIn(1, maxEdge)
        if (targetWidth == width && targetHeight == height) return null

        return OcrBitmapScaleMapping(
            sourceWidth = width,
            sourceHeight = height,
            targetWidth = targetWidth,
            targetHeight = targetHeight
        )
    }
}
