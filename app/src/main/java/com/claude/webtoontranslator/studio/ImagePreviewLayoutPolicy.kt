package com.claude.webtoontranslator.studio

import kotlin.math.min

/**
 * Maps OCR pixel coordinates into the fitted preview's Compose dp coordinate
 * space. Bounds are clipped to the bitmap so malformed OCR geometry cannot
 * place overlays outside the original artwork.
 */
internal data class FittedImageLayout(
    val widthDp: Float,
    val heightDp: Float,
    val dpPerPixel: Float
)

internal data class PreviewOverlayBounds(
    val leftDp: Float,
    val topDp: Float,
    val widthDp: Float,
    val heightDp: Float
)

internal object ImagePreviewLayoutPolicy {
    fun fit(
        imageWidthPixels: Int,
        imageHeightPixels: Int,
        availableWidthDp: Float,
        availableHeightDp: Float
    ): FittedImageLayout {
        require(imageWidthPixels > 0 && imageHeightPixels > 0)
        require(availableWidthDp.isFinite() && availableHeightDp.isFinite())
        require(availableWidthDp > 0f && availableHeightDp > 0f)

        val scale = min(
            availableWidthDp / imageWidthPixels,
            availableHeightDp / imageHeightPixels
        )
        return FittedImageLayout(
            widthDp = imageWidthPixels * scale,
            heightDp = imageHeightPixels * scale,
            dpPerPixel = scale
        )
    }

    fun mapBounds(
        left: Int,
        top: Int,
        right: Int,
        bottom: Int,
        imageWidthPixels: Int,
        imageHeightPixels: Int,
        dpPerPixel: Float
    ): PreviewOverlayBounds? {
        if (
            imageWidthPixels <= 0 ||
            imageHeightPixels <= 0 ||
            !dpPerPixel.isFinite() ||
            dpPerPixel <= 0f
        ) return null

        val safeLeft = left.coerceIn(0, imageWidthPixels)
        val safeTop = top.coerceIn(0, imageHeightPixels)
        val safeRight = right.coerceIn(0, imageWidthPixels)
        val safeBottom = bottom.coerceIn(0, imageHeightPixels)
        if (safeRight <= safeLeft || safeBottom <= safeTop) return null

        return PreviewOverlayBounds(
            leftDp = safeLeft * dpPerPixel,
            topDp = safeTop * dpPerPixel,
            widthDp = (safeRight - safeLeft) * dpPerPixel,
            heightDp = (safeBottom - safeTop) * dpPerPixel
        )
    }
}
