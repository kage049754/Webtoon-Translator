package com.claude.webtoontranslator.service

import kotlin.math.max
import kotlin.math.min

/** Pure geometry policy for OCR replacement patches. */
internal object OverlayReplacementBoundsPolicy {
    data class Bounds(
        val left: Float,
        val top: Float,
        val right: Float,
        val bottom: Float
    ) {
        val width: Float get() = right - left
        val height: Float get() = bottom - top
    }

    /**
     * Computes all patches in O(n log n) time using four sorted edge indexes.
     * For each side, only the nearest separated neighbor can constrain the
     * expansion. Sorting each edge once and binary-searching that edge for
     * every source box avoids materializing N neighbor lists of size N.
     */
    fun expandAll(
        boxes: List<Bounds>,
        viewWidth: Float,
        viewHeight: Float,
        neighborGap: Float = 4f
    ): List<Bounds> {
        require(viewWidth.isFinite() && viewWidth >= 0f)
        require(viewHeight.isFinite() && viewHeight >= 0f)
        require(neighborGap.isFinite() && neighborGap >= 0f)
        require(boxes.all {
            it.left.isFinite() && it.top.isFinite() &&
                it.right.isFinite() && it.bottom.isFinite() &&
                it.left <= it.right && it.top <= it.bottom &&
                it.left >= 0f && it.top >= 0f &&
                it.right <= viewWidth && it.bottom <= viewHeight
        })
        if (boxes.isEmpty()) return emptyList()

        data class IndexedBounds(val index: Int, val bounds: Bounds)
        val indexed = boxes.mapIndexed { index, bounds -> IndexedBounds(index, bounds) }
        val byRight = indexed.sortedWith(compareBy<IndexedBounds> { it.bounds.right }.thenBy { it.index })
        val byLeft = indexed.sortedWith(compareBy<IndexedBounds> { it.bounds.left }.thenBy { it.index })
        val byBottom = indexed.sortedWith(compareBy<IndexedBounds> { it.bounds.bottom }.thenBy { it.index })
        val byTop = indexed.sortedWith(compareBy<IndexedBounds> { it.bounds.top }.thenBy { it.index })

        fun lastAtMost(
            sorted: List<IndexedBounds>, excludedIndex: Int, threshold: Float,
            coordinate: (Bounds) -> Float
        ): Bounds? {
            var low = 0
            var high = sorted.size
            while (low < high) {
                val middle = (low + high) ushr 1
                if (coordinate(sorted[middle].bounds) <= threshold) low = middle + 1
                else high = middle
            }
            var candidate = low - 1
            if (candidate >= 0 && sorted[candidate].index == excludedIndex) candidate--
            return sorted.getOrNull(candidate)?.bounds
        }

        fun firstAtLeast(
            sorted: List<IndexedBounds>, excludedIndex: Int, threshold: Float,
            coordinate: (Bounds) -> Float
        ): Bounds? {
            var low = 0
            var high = sorted.size
            while (low < high) {
                val middle = (low + high) ushr 1
                if (coordinate(sorted[middle].bounds) < threshold) low = middle + 1
                else high = middle
            }
            var candidate = low
            if (candidate < sorted.size && sorted[candidate].index == excludedIndex) candidate++
            return sorted.getOrNull(candidate)?.bounds
        }

        return boxes.mapIndexed { index, box ->
            val horizontalGrowth = min(max(4f, box.height * 0.30f), max(4f, box.width * 0.22f))
            val verticalGrowth = max(3f, box.height * 0.20f)
            var left = (box.left - horizontalGrowth).coerceAtLeast(0f)
            var top = (box.top - verticalGrowth).coerceAtLeast(0f)
            var right = (box.right + horizontalGrowth).coerceAtMost(viewWidth)
            var bottom = (box.bottom + verticalGrowth).coerceAtMost(viewHeight)

            lastAtMost(byRight, index, box.left) { it.right }?.let {
                left = max(left, it.right + neighborGap)
            }
            firstAtLeast(byLeft, index, box.right) { it.left }?.let {
                right = min(right, it.left - neighborGap)
            }
            lastAtMost(byBottom, index, box.top) { it.bottom }?.let {
                top = max(top, it.bottom + neighborGap)
            }
            firstAtLeast(byTop, index, box.bottom) { it.top }?.let {
                bottom = min(bottom, it.top - neighborGap)
            }

            Bounds(
                left = min(left, box.left), top = min(top, box.top),
                right = max(right, box.right), bottom = max(bottom, box.bottom)
            )
        }
    }
    fun expand(
        box: Bounds,
        neighbors: List<Bounds>,
        viewWidth: Float,
        viewHeight: Float,
        neighborGap: Float = 4f
    ): Bounds {
        val horizontalGrowth = min(
            max(4f, box.height * 0.30f),
            max(4f, box.width * 0.22f)
        )
        val verticalGrowth = max(3f, box.height * 0.20f)
        var left = (box.left - horizontalGrowth).coerceAtLeast(0f)
        var top = (box.top - verticalGrowth).coerceAtLeast(0f)
        var right = (box.right + horizontalGrowth).coerceAtMost(viewWidth)
        var bottom = (box.bottom + verticalGrowth).coerceAtMost(viewHeight)

        neighbors.forEach { neighbor ->
            // A patch can collide with a diagonal neighbor even when the two
            // original OCR boxes do not overlap on either axis. Constrain each
            // side on which the neighbor is already separated from the source
            // box, not only sides whose orthogonal bands overlap.
            if (neighbor.right <= box.left) {
                left = max(left, neighbor.right + neighborGap)
            }
            if (neighbor.left >= box.right) {
                right = min(right, neighbor.left - neighborGap)
            }
            if (neighbor.bottom <= box.top) {
                top = max(top, neighbor.bottom + neighborGap)
            }
            if (neighbor.top >= box.bottom) {
                bottom = min(bottom, neighbor.top - neighborGap)
            }
        }

        return Bounds(
            left = min(left, box.left),
            top = min(top, box.top),
            right = max(right, box.right),
            bottom = max(bottom, box.bottom)
        )
    }
}
