package com.claude.webtoontranslator.service

/**
 * Pure layout policy for vertical CJK text.
 *
 * Input clusters are already grapheme-safe. Consecutive clusters fill each
 * column from top to bottom; columns are returned in reading order, so the
 * renderer places the first column at the right and proceeds leftward.
 */
internal object VerticalTextLayoutPolicy {
    fun columns(clusters: List<String>, rowsPerColumn: Int): List<List<String>> {
        if (clusters.isEmpty()) return emptyList()
        return clusters.chunked(rowsPerColumn.coerceAtLeast(1))
    }
}
