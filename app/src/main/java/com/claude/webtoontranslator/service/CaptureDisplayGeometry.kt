package com.claude.webtoontranslator.service

/**
 * Immutable dimensions used by the capture virtual display and its ImageReader.
 */
internal data class CaptureDisplayGeometry(
    val widthPixels: Int,
    val heightPixels: Int,
    val densityDpi: Int
) {
    fun isValid(): Boolean = widthPixels > 0 && heightPixels > 0 && densityDpi > 0
}

internal object CaptureDisplayGeometryPolicy {
    fun fromBounds(
        widthPixels: Int,
        heightPixels: Int,
        densityDpi: Int
    ): CaptureDisplayGeometry? =
        CaptureDisplayGeometry(widthPixels, heightPixels, densityDpi)
            .takeIf { it.isValid() }

    fun requiresReconfigure(
        current: CaptureDisplayGeometry,
        next: CaptureDisplayGeometry
    ): Boolean = next.isValid() && current != next

    fun forCapturedContent(
        displayGeometry: CaptureDisplayGeometry,
        contentWidth: Int,
        contentHeight: Int
    ): CaptureDisplayGeometry? =
        CaptureDisplayGeometry(
            contentWidth,
            contentHeight,
            displayGeometry.densityDpi
        ).takeIf { it.isValid() }

    fun cropWidth(sourceWidth: Int, geometry: CaptureDisplayGeometry): Int =
        geometry.widthPixels.coerceAtMost(sourceWidth)

    fun cropHeight(sourceHeight: Int, geometry: CaptureDisplayGeometry): Int =
        geometry.heightPixels.coerceAtMost(sourceHeight)
}
