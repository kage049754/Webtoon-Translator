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
    const val LONG_PAGE_ASPECT_RATIO = 2.0
    fun forDimensions(
        width: Int,
        height: Int,
        performanceMode: String
    ): OcrBitmapScaleMapping? {
        require(width > 0 && height > 0) { "OCR image dimensions must be positive" }

        // Preserve the previous full-resolution path for Full coverage. Only
        // Fast mode trades excess pixels for lower OCR CPU/native memory use.
        if (performanceMode != "fast") return null

        val maxEdge = FAST_MAX_EDGE
        val longestEdge = maxOf(width, height)
        if (longestEdge <= maxEdge) return null

        val shortestEdge = minOf(width, height)
        val aspectRatio = longestEdge.toDouble() / shortestEdge.toDouble()
        // Preserve lettering scale for long comic strips. TextRecognitionManager
        // tiles these images; shrinking the full strip would erase small dialogue.
        val scale = when {
            aspectRatio >= LONG_PAGE_ASPECT_RATIO && shortestEdge <= maxEdge -> return null
            aspectRatio >= LONG_PAGE_ASPECT_RATIO -> maxEdge.toDouble() / shortestEdge.toDouble()
            else -> maxEdge.toDouble() / longestEdge.toDouble()
        }
        val targetWidth = (width * scale).roundToInt().coerceAtLeast(1)
        val targetHeight = (height * scale).roundToInt().coerceAtLeast(1)
        if (targetWidth == width && targetHeight == height) return null

        return OcrBitmapScaleMapping(
            sourceWidth = width,
            sourceHeight = height,
            targetWidth = targetWidth,
            targetHeight = targetHeight
        )
    }
}
