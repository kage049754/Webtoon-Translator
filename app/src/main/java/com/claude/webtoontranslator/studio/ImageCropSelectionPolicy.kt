package com.claude.webtoontranslator.studio

import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min

/** Integer crop coordinates in the source bitmap's pixel space. */
internal data class ImageCropBounds(
    val left: Int,
    val top: Int,
    val right: Int,
    val bottom: Int
) {
    val width: Int get() = right - left
    val height: Int get() = bottom - top
}

/**
 * Converts a drag rectangle drawn over the fitted preview into source-image
 * pixel coordinates. The returned bounds are always inside the source bitmap.
 */
internal object ImageCropSelectionPolicy {
    const val MIN_CROP_EDGE_PIXELS = 24

    fun mapPreviewSelection(
        startX: Float,
        startY: Float,
        endX: Float,
        endY: Float,
        viewportWidthPx: Int,
        viewportHeightPx: Int,
        imageWidthPixels: Int,
        imageHeightPixels: Int,
        minCropEdgePixels: Int = MIN_CROP_EDGE_PIXELS
    ): ImageCropBounds? {
        if (
            viewportWidthPx <= 0 ||
            viewportHeightPx <= 0 ||
            imageWidthPixels <= 0 ||
            imageHeightPixels <= 0 ||
            minCropEdgePixels <= 0
        ) return null

        if (!startX.isFinite() || !startY.isFinite() || !endX.isFinite() || !endY.isFinite()) {
            return null
        }

        val previewLeft = min(startX, endX).coerceIn(0f, viewportWidthPx.toFloat())
        val previewTop = min(startY, endY).coerceIn(0f, viewportHeightPx.toFloat())
        val previewRight = max(startX, endX).coerceIn(0f, viewportWidthPx.toFloat())
        val previewBottom = max(startY, endY).coerceIn(0f, viewportHeightPx.toFloat())

        val left = floor(previewLeft / viewportWidthPx * imageWidthPixels)
            .toInt().coerceIn(0, imageWidthPixels)
        val top = floor(previewTop / viewportHeightPx * imageHeightPixels)
            .toInt().coerceIn(0, imageHeightPixels)
        val right = ceil(previewRight / viewportWidthPx * imageWidthPixels)
            .toInt().coerceIn(0, imageWidthPixels)
        val bottom = ceil(previewBottom / viewportHeightPx * imageHeightPixels)
            .toInt().coerceIn(0, imageHeightPixels)

        if (right - left < minCropEdgePixels || bottom - top < minCropEdgePixels) {
            return null
        }

        return ImageCropBounds(left, top, right, bottom)
    }
}
