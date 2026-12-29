package com.claude.webtoontranslator.ocr

/** Geometry in image pixels. */
data class LineBounds(val left: Int, val top: Int, val right: Int, val bottom: Int) {
    val width: Int get() = (right - left).coerceAtLeast(1)
    val height: Int get() = (bottom - top).coerceAtLeast(1)
}

/** Conservative grouping of successive horizontal lines in a speech bubble. */
object LineGroupingPolicy {
    fun canJoin(previous: LineBounds, next: LineBounds): Boolean {
        val minHeight = minOf(previous.height, next.height).toFloat()
        val maxHeight = maxOf(previous.height, next.height).toFloat()
        if (maxHeight > minHeight * 2.2f) return false
        if (next.top < previous.top + minHeight * 0.45f) return false

        val gap = next.top - previous.bottom
        if (gap < -minHeight * 0.2f || gap > minHeight * 0.8f) return false

        val overlap = (minOf(previous.right, next.right) - maxOf(previous.left, next.left))
            .coerceAtLeast(0)
        val overlapRatio = overlap.toFloat() / minOf(previous.width, next.width)
        if (overlapRatio < 0.6f) return false

        val previousCenter = (previous.left.toFloat() + previous.right) / 2f
        val nextCenter = (next.left.toFloat() + next.right) / 2f
        val centerDistance = kotlin.math.abs(previousCenter - nextCenter)

        // Short lines may be left-aligned, but a narrow line far to one side
        // is more likely to belong to a neighboring bubble.
        return centerDistance <= maxOf(previous.width, next.width) * 0.4f
    }
}
