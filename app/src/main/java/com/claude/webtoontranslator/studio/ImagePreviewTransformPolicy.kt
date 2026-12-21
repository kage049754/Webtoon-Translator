package com.claude.webtoontranslator.studio

/**
 * Pure transform math for the in-memory page preview.
 *
 * Translation offsets use pixels in the preview container's coordinate space.
 * Keeping this policy independent of Compose lets boundary behavior be tested.
 */
internal data class ImagePreviewTransform(
    val scale: Float = 1f,
    val translationX: Float = 0f,
    val translationY: Float = 0f
)

internal object ImagePreviewTransformPolicy {
    const val MIN_SCALE = 1f
    const val MAX_SCALE = 4f

    fun applyGesture(
        current: ImagePreviewTransform,
        panX: Float,
        panY: Float,
        zoomFactor: Float,
        viewportWidthPx: Int,
        viewportHeightPx: Int
    ): ImagePreviewTransform {
        require(zoomFactor.isFinite() && zoomFactor > 0f) {
            "Zoom factor must be finite and positive"
        }

        val nextScale = (current.scale.coerceIn(MIN_SCALE, MAX_SCALE) * zoomFactor)
            .coerceIn(MIN_SCALE, MAX_SCALE)
        if (nextScale <= MIN_SCALE) return reset()

        if (viewportWidthPx <= 0 || viewportHeightPx <= 0) {
            return ImagePreviewTransform(scale = nextScale)
        }

        val maxPanX = viewportWidthPx * (nextScale - 1f) / 2f
        val maxPanY = viewportHeightPx * (nextScale - 1f) / 2f
        val safePanX = panX.takeIf(Float::isFinite) ?: 0f
        val safePanY = panY.takeIf(Float::isFinite) ?: 0f

        return ImagePreviewTransform(
            scale = nextScale,
            translationX = (current.translationX + safePanX).coerceIn(-maxPanX, maxPanX),
            translationY = (current.translationY + safePanY).coerceIn(-maxPanY, maxPanY)
        )
    }

    fun zoomBy(
        current: ImagePreviewTransform,
        factor: Float,
        viewportWidthPx: Int,
        viewportHeightPx: Int
    ): ImagePreviewTransform = applyGesture(
        current = current,
        panX = 0f,
        panY = 0f,
        zoomFactor = factor,
        viewportWidthPx = viewportWidthPx,
        viewportHeightPx = viewportHeightPx
    )

    fun reset(): ImagePreviewTransform = ImagePreviewTransform()
}
