package com.claude.webtoontranslator.ocr

/** Coordinates for one temporary OCR crop in source-bitmap pixels. */
internal data class OcrImageTileBounds(
    val left: Int,
    val top: Int,
    val right: Int,
    val bottom: Int
) {
    val width: Int get() = right - left
    val height: Int get() = bottom - top
}

/** Sequential bounded page crops with overlap for glyphs crossing tile seams. */
internal object OcrImageTilingPolicy {
    const val MAX_TILE_EDGE = 2_560
    const val OVERLAP_PIXELS = 256

    fun tiles(
        width: Int,
        height: Int,
        maxEdge: Int = MAX_TILE_EDGE,
        overlap: Int = OVERLAP_PIXELS
    ): List<OcrImageTileBounds> {
        require(width > 0 && height > 0) { "Image dimensions must be positive" }
        require(maxEdge > 0) { "Maximum tile edge must be positive" }
        require(overlap >= 0 && overlap < maxEdge) { "Tile overlap must be smaller than the tile edge" }

        val horizontalStarts = starts(width, maxEdge, overlap)
        val verticalStarts = starts(height, maxEdge, overlap)
        return buildList(horizontalStarts.size * verticalStarts.size) {
            verticalStarts.forEach { top ->
                horizontalStarts.forEach { left ->
                    add(OcrImageTileBounds(
                        left = left,
                        top = top,
                        right = minOf(width, left + maxEdge),
                        bottom = minOf(height, top + maxEdge)
                    ))
                }
            }
        }
    }

    private fun starts(length: Int, maxEdge: Int, overlap: Int): List<Int> {
        if (length <= maxEdge) return listOf(0)
        val stride = maxEdge - overlap
        return buildList {
            var start = 0
            while (start < length) {
                add(start)
                if (start + maxEdge >= length) break
                start += stride
            }
        }
    }
}
