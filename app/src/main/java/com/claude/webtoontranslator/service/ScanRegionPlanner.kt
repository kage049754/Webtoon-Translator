package com.claude.webtoontranslator.service

data class ScanRegionPlan(val crop: FrameRegion?, val retainedIndices: List<Int>)

/** Plans a scan in screen coordinates while keeping existing bubbles intact. */
object ScanRegionPlanner {
    private fun intersects(a: FrameRegion, b: FrameRegion) =
        a.left < b.right && a.right > b.left && a.top < b.bottom && a.bottom > b.top

    fun plan(bounds: FrameRegion, changed: FrameRegion, bubbles: List<FrameRegion>): ScanRegionPlan {
        var region = FrameRegion(
            (bounds.left + changed.left).coerceIn(bounds.left, bounds.right - 1),
            (bounds.top + changed.top).coerceIn(bounds.top, bounds.bottom - 1),
            (bounds.left + changed.right).coerceIn(bounds.left + 1, bounds.right),
            (bounds.top + changed.bottom).coerceIn(bounds.top + 1, bounds.bottom)
        )
        if (region.right <= region.left || region.bottom <= region.top) return ScanRegionPlan(null, emptyList())
        var expanded: Boolean
        do {
            expanded = false
            for (bubble in bubbles) {
                if (!intersects(region, bubble)) continue
                val next = FrameRegion(
                    minOf(region.left, bubble.left).coerceAtLeast(bounds.left),
                    minOf(region.top, bubble.top).coerceAtLeast(bounds.top),
                    maxOf(region.right, bubble.right).coerceAtMost(bounds.right),
                    maxOf(region.bottom, bubble.bottom).coerceAtMost(bounds.bottom)
                )
                if (next != region) {
                    region = next
                    expanded = true
                }
            }
        } while (expanded)
        if (region.area >= bounds.area * 0.45 || region.right - region.left < 20 || region.bottom - region.top < 20) {
            return ScanRegionPlan(null, emptyList())
        }
        return ScanRegionPlan(region, bubbles.indices.filterNot { intersects(region, bubbles[it]) })
    }
}
