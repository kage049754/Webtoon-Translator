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
            val verticalOverlap =
                min(box.bottom, neighbor.bottom) > max(box.top, neighbor.top)
            val horizontalOverlap =
                min(box.right, neighbor.right) > max(box.left, neighbor.left)
            if (verticalOverlap) {
                if (neighbor.right <= box.left) {
                    left = max(left, neighbor.right + neighborGap)
                }
                if (neighbor.left >= box.right) {
                    right = min(right, neighbor.left - neighborGap)
                }
            }
            if (horizontalOverlap) {
                if (neighbor.bottom <= box.top) {
                    top = max(top, neighbor.bottom + neighborGap)
                }
                if (neighbor.top >= box.bottom) {
                    bottom = min(bottom, neighbor.top - neighborGap)
                }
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
