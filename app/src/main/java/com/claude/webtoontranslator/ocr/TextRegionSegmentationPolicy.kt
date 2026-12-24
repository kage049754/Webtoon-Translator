package com.claude.webtoontranslator.ocr

import android.graphics.Rect

/** Direction used by OCR grouping and the replacement typesetter. */
enum class TextWritingMode {
    HORIZONTAL,
    VERTICAL
}

/** Pure, session-only text-region grouping policy. */
internal object TextRegionSegmentationPolicy {
    data class Region(
        val text: String,
        val bounds: Rect,
        val confidence: Float = 0f,
        val writingMode: TextWritingMode = TextWritingMode.HORIZONTAL
    )

    fun detectWritingMode(text: String, bounds: Rect): TextWritingMode {
        val hasVerticalScript = text.any { character ->
            character in '\u3040'..'\u30ff' ||
                character in '\u3400'..'\u4dbf' ||
                character in '\u4e00'..'\u9fff' ||
                character in '\uf900'..'\ufaff' ||
                character in '\uac00'..'\ud7af'
        }
        return if (
            hasVerticalScript &&
            bounds.height().toLong() * 100L >= bounds.width().toLong() * 118L
        ) TextWritingMode.VERTICAL else TextWritingMode.HORIZONTAL
    }

    /**
     * Joins only nearby OCR lines that share a plausible bubble axis.
     * Horizontal lines join by vertical proximity; vertical columns join by
     * horizontal proximity. Region growth is capped relative to the seed box
     * to avoid chaining across unrelated dialogue or artwork.
     */
    fun mergeNearbyLines(lines: List<Region>): List<Region> {
        if (lines.isEmpty()) return emptyList()
        val ordered = lines.indices.sortedWith(
            compareBy<Int> { lines[it].bounds.top }
                .thenBy { lines[it].bounds.left }
                .thenBy { lines[it].bounds.bottom }
        )
        val used = BooleanArray(lines.size)
        val output = mutableListOf<Region>()

        for (seedIndex in ordered) {
            if (used[seedIndex]) continue
            val seed = lines[seedIndex]
            val mode = seed.writingMode
            val cluster = mutableListOf(seed)
            val union = Rect(seed.bounds)
            used[seedIndex] = true

            var changed = true
            while (changed) {
                changed = false
                for (candidateIndex in ordered) {
                    if (used[candidateIndex]) continue
                    val candidate = lines[candidateIndex]
                    if (candidate.writingMode != mode) continue
                    val box = candidate.bounds
                    val canJoin = when (mode) {
                        TextWritingMode.HORIZONTAL -> canJoinHorizontal(
                            union, box, seed.bounds
                        )
                        TextWritingMode.VERTICAL -> canJoinVertical(
                            union, box, seed.bounds
                        )
                    }
                    if (canJoin) {
                        cluster += candidate
                        union.union(box)
                        used[candidateIndex] = true
                        changed = true
                    }
                }
            }

            val readingOrder = when (mode) {
                TextWritingMode.HORIZONTAL -> cluster.sortedWith(
                    compareBy<Region> { it.bounds.top }.thenBy { it.bounds.left }
                )
                TextWritingMode.VERTICAL -> cluster.sortedWith(
                    compareByDescending<Region> { it.bounds.right }
                        .thenBy { it.bounds.top }
                )
            }
            val joinedText = readingOrder.joinToString(
                separator = if (
                    mode == TextWritingMode.VERTICAL ||
                    readingOrder.any { region -> region.text.any(::isCjk) }
                ) "" else " "
            ) { it.text }.trim()

            val confidences = cluster.map { it.confidence }.filter { it > 0f && it.isFinite() }
            output += Region(
                text = joinedText,
                bounds = Rect(union),
                confidence = confidences.average().takeIf { it.isFinite() }?.toFloat() ?: 0f,
                writingMode = mode
            )
        }

        return output.sortedWith(
            compareBy<Region> { it.bounds.top }.thenBy { it.bounds.left }
        )
    }

    private fun canJoinHorizontal(current: Rect, candidate: Rect, seed: Rect): Boolean {
        val gap = candidate.top - current.bottom
        val referenceHeight = seed.height().coerceAtLeast(1)
        val overlap = horizontalOverlap(current, candidate)
        val maxHeight = referenceHeight.toLong() * 8L
        return gap >= -referenceHeight &&
            gap <= (referenceHeight * 1.1f).toInt() &&
            overlap >= 0.45f &&
            current.height().toLong() + candidate.height().toLong() <= maxHeight
    }

    private fun canJoinVertical(current: Rect, candidate: Rect, seed: Rect): Boolean {
        val horizontalGap = when {
            candidate.left > current.right -> candidate.left - current.right
            current.left > candidate.right -> current.left - candidate.right
            else -> 0
        }
        val referenceWidth = seed.width().coerceAtLeast(1)
        val overlap = verticalOverlap(current, candidate)
        val maxWidth = referenceWidth.toLong() * 8L
        return horizontalGap >= -referenceWidth &&
            horizontalGap <= (referenceWidth * 1.1f).toInt() &&
            overlap >= 0.45f &&
            current.width().toLong() + candidate.width().toLong() <= maxWidth
    }

    private fun horizontalOverlap(a: Rect, b: Rect): Float {
        val overlap = (minOf(a.right, b.right) - maxOf(a.left, b.left)).coerceAtLeast(0)
        return overlap.toFloat() / minOf(a.width(), b.width()).coerceAtLeast(1)
    }

    private fun verticalOverlap(a: Rect, b: Rect): Float {
        val overlap = (minOf(a.bottom, b.bottom) - maxOf(a.top, b.top)).coerceAtLeast(0)
        return overlap.toFloat() / minOf(a.height(), b.height()).coerceAtLeast(1)
    }

    private fun isCjk(character: Char): Boolean =
        character in '\u3040'..'\u30ff' ||
            character in '\u3400'..'\u4dbf' ||
            character in '\u4e00'..'\u9fff' ||
            character in '\uf900'..'\ufaff' ||
            character in '\uac00'..'\ud7af'
}
