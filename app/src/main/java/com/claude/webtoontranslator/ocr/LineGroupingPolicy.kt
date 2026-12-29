package com.claude.webtoontranslator.ocr

/** Geometry in image pixels. */
data class LineBounds(val left: Int, val top: Int, val right: Int, val bottom: Int) {
    val width: Int get() = (right - left).coerceAtLeast(1)
    val height: Int get() = (bottom - top).coerceAtLeast(1)
}

enum class WritingOrientation {
    HORIZONTAL,
    VERTICAL
}

/** Conservative grouping of successive lines within the same dialogue region. */
object LineGroupingPolicy {
    private const val ORIENTATION_RATIO = 1.6f

    fun orientationOf(bounds: LineBounds): WritingOrientation =
        if (bounds.height >= bounds.width * ORIENTATION_RATIO) {
            WritingOrientation.VERTICAL
        } else {
            WritingOrientation.HORIZONTAL
        }

    /**
     * Returns the horizontal sort coordinate for the detected writing mode.
     * Horizontal text reads left-to-right; vertical CJK columns read right-to-left.
     */
    fun readingOrderX(
        bounds: LineBounds,
        orientation: WritingOrientation? = null
    ): Int = if ((orientation ?: orientationOf(bounds)) == WritingOrientation.VERTICAL) {
        -bounds.left
    } else {
        bounds.left
    }

    fun canJoin(previous: LineBounds, next: LineBounds): Boolean =
        canJoin(previous, next, orientationOf(previous))

    fun canJoin(
        previous: LineBounds,
        next: LineBounds,
        orientation: WritingOrientation
    ): Boolean {
        if (orientationOf(previous) != orientation || orientationOf(next) != orientation) return false

        return when (orientation) {
            WritingOrientation.HORIZONTAL -> canJoinHorizontal(previous, next)
            WritingOrientation.VERTICAL -> canJoinVertical(previous, next)
        }
    }

    private fun canJoinHorizontal(previous: LineBounds, next: LineBounds): Boolean {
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

    private fun canJoinVertical(previous: LineBounds, next: LineBounds): Boolean {
        val minWidth = minOf(previous.width, next.width).toFloat()
        val maxWidth = maxOf(previous.width, next.width).toFloat()
        if (maxWidth > minWidth * 2.2f) return false

        // The next vertical column must be immediately to the left of the
        // previous one, allowing a small overlap for skewed OCR boxes.
        val gap = previous.left - next.right
        if (gap < -minWidth * 0.2f || gap > minWidth * 0.8f) return false

        val overlap = (minOf(previous.bottom, next.bottom) - maxOf(previous.top, next.top))
            .coerceAtLeast(0)
        val overlapRatio = overlap.toFloat() / minOf(previous.height, next.height)
        if (overlapRatio < 0.6f) return false

        val previousCenter = (previous.top.toFloat() + previous.bottom) / 2f
        val nextCenter = (next.top.toFloat() + next.bottom) / 2f
        val centerDistance = kotlin.math.abs(previousCenter - nextCenter)

        return centerDistance <= maxOf(previous.height, next.height) * 0.4f
    }
}
