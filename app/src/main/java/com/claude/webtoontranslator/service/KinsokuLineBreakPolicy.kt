package com.claude.webtoontranslator.service

/**
 * Conservative Japanese kinsoku rules for rendered dialogue.
 *
 * A line must not begin with closing punctuation or small kana/prolonged-sound
 * marks, and must not end with an opening bracket/quote. ICU supplies locale
 * line-break units; these checks protect the stricter comic-bubble layout when
 * an oversized unit must be split to fit a small OCR region.
 */
internal object KinsokuLineBreakPolicy {
    private const val PROHIBITED_LINE_START =
        "、。，．・：；？！‼⁇⁈⁉)]}〕〉》」』】〙〗〟’”｠»）］｝" +
            "ぁぃぅぇぉっゃゅょゎゕゖァィゥェォッャュョヮヵヶーｧｨｩｪｫｯｬｭｮｰ"

    private const val PROHIBITED_LINE_END =
        "([{〔〈《「『【〘〖〝‘“｟«（［｛"

    private val prohibitedLineStartCodePoints = PROHIBITED_LINE_START.map { it.code }.toSet()
    private val prohibitedLineEndCodePoints = PROHIBITED_LINE_END.map { it.code }.toSet()

    fun canBreakBetween(leftCluster: String, rightCluster: String): Boolean {
        val left = lastCodePoint(leftCluster) ?: return true
        val right = firstCodePoint(rightCluster) ?: return true
        return left !in prohibitedLineEndCodePoints &&
            right !in prohibitedLineStartCodePoints
    }

    /**
     * Returns the first cluster that must move with [nextCluster] when a line
     * overflows. The returned prefix can safely end a line. A result of
     * clusters.size means the break before nextCluster is already legal; zero
     * means the whole current sequence must stay together rather than violate
     * kinsoku.
     */
    fun carryStartForBreak(
        clusters: List<String>,
        nextCluster: String
    ): Int {
        if (clusters.isEmpty()) return 0
        var start = clusters.size
        if (canBreakBetween(clusters.last(), nextCluster)) return start

        start--
        while (start > 0 && !canBreakBetween(clusters[start - 1], clusters[start])) {
            start--
        }
        return start
    }

    fun hasLineBreakViolation(lines: List<String>): Boolean = lines.any { line ->
        hasLineStartViolation(line) || hasLineEndViolation(line)
    }

    fun hasLineStartViolation(line: String): Boolean =
        firstCodePoint(line.trimStart())?.let { it in prohibitedLineStartCodePoints } == true

    fun hasLineEndViolation(line: String): Boolean =
        lastCodePoint(line.trimEnd())?.let { it in prohibitedLineEndCodePoints } == true

    private fun firstCodePoint(text: String): Int? {
        val trimmed = text.trimStart()
        if (trimmed.isEmpty()) return null
        return trimmed.codePointAt(0)
    }

    private fun lastCodePoint(text: String): Int? {
        val trimmed = text.trimEnd()
        if (trimmed.isEmpty()) return null
        return trimmed.codePointBefore(trimmed.length)
    }
}
