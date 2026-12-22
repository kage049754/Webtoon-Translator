package com.claude.webtoontranslator.ocr

/** Pure coordinate wrapper so reading order can be tested without Android graphics. */
internal data class ReadingOrderItem<T>(
    val value: T,
    val left: Int,
    val top: Int,
    val bottom: Int
)

/**
 * Groups vertically overlapping items into rows, orders rows top-to-bottom,
 * then orders each row in the script's reading direction.
 */
internal object ReadingOrderPolicy {
    private fun center(item: ReadingOrderItem<*>): Double =
        (item.top.toDouble() + item.bottom.toDouble()) / 2.0

    fun <T> sort(
        items: List<ReadingOrderItem<T>>,
        rightToLeft: Boolean
    ): List<T> {
        if (items.size < 2) return items.map { it.value }

        val rows = mutableListOf<MutableList<ReadingOrderItem<T>>>()

        for (item in items.sortedBy(::center)) {
            var bestRowIndex = -1
            var bestOverlap = 0.35f

            rows.forEachIndexed { index, row ->
                val rowTop = row.minOf { it.top }
                val rowBottom = row.maxOf { it.bottom }
                val overlap = (
                    minOf(item.bottom, rowBottom) - maxOf(item.top, rowTop)
                ).coerceAtLeast(0)
                val smallerHeight = minOf(
                    (item.bottom - item.top).coerceAtLeast(1),
                    (rowBottom - rowTop).coerceAtLeast(1)
                )
                val ratio = overlap.toFloat() / smallerHeight

                if (ratio > bestOverlap) {
                    bestOverlap = ratio
                    bestRowIndex = index
                }
            }

            if (bestRowIndex >= 0) {
                rows[bestRowIndex].add(item)
            } else {
                rows += mutableListOf(item)
            }
        }

        rows.sortBy { row ->
            row.map(::center).average()
        }

        return rows.flatMap { row ->
            val ordered = if (rightToLeft) {
                row.sortedWith(compareByDescending<ReadingOrderItem<T>> { it.left }.thenBy { it.top })
            } else {
                row.sortedWith(compareBy<ReadingOrderItem<T>> { it.left }.thenBy { it.top })
            }
            ordered.map { it.value }
        }
    }
}
