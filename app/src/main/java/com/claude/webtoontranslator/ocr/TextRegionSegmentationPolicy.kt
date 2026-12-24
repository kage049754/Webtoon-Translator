package com.claude.webtoontranslator.ocr

/** Direction used by OCR grouping and the replacement typesetter. */
enum class TextWritingMode {
    HORIZONTAL,
    VERTICAL
}

/** Pure Kotlin geometry and session-only text-region grouping policy. */
internal object TextRegionSegmentationPolicy {
    data class Bounds(
        val left: Int,
        val top: Int,
        val right: Int,
        val bottom: Int
    ) {
        val width: Int get() = (right - left).coerceAtLeast(0)
        val height: Int get() = (bottom - top).coerceAtLeast(0)

        fun union(other: Bounds): Bounds = Bounds(
            left = minOf(left, other.left),
            top = minOf(top, other.top),
            right = maxOf(right, other.right),
            bottom = maxOf(bottom, other.bottom)
        )
    }

    data class Region(
        val text: String,
        val bounds: Bounds,
        val confidence: Float = 0f,
        val writingMode: TextWritingMode = TextWritingMode.HORIZONTAL
    )

    fun detectWritingMode(text: String, bounds: Bounds): TextWritingMode {
        val hasVerticalScript = text.any { character ->
            character in '\u3040'..'\u30ff' ||
                character in '\u3400'..'\u4dbf' ||
                character in '\u4e00'..'\u9fff' ||
                character in '\uf900'..'\ufaff' ||
                character in '\uac00'..'\ud7af'
        }
        return if (
            hasVerticalScript &&
            bounds.height.toLong() * 100L >= bounds.width.toLong() * 118L
        ) TextWritingMode.VERTICAL else TextWritingMode.HORIZONTAL
    }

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
            var union = seed.bounds
            used[seedIndex] = true

            var changed = true
            while (changed) {
                changed = false
                for (candidateIndex in ordered) {
                    if (used[candidateIndex]) continue
                    val candidate = lines[candidateIndex]
                    if (candidate.writingMode != mode) continue
                    val canJoin = when (mode) {
                        TextWritingMode.HORIZONTAL -> canJoinHorizontal(
                            union, candidate.bounds, seed.bounds
                        )
                        TextWritingMode.VERTICAL -> canJoinVertical(
                            union, candidate.bounds, seed.bounds
                        )
                    }
                    if (canJoin) {
                        cluster += candidate
                        union = union.union(candidate.bounds)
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
                bounds = union,
                confidence = confidences.average().takeIf { it.isFinite() }?.toFloat() ?: 0f,
                writingMode = mode
            )
        }

        return output.sortedWith(
            compareBy<Region> { it.bounds.top }.thenBy { it.bounds.left }
        )
    }

    private fun canJoinHorizontal(current: Bounds, candidate: Bounds, seed: Bounds): Boolean {
        val gap = candidate.top - current.bottom
        val referenceHeight = seed.height.coerceAtLeast(1)
        val overlap = horizontalOverlap(current, candidate)
        val maxHeight = referenceHeight.toLong() * 8L
        return gap >= -referenceHeight &&
            gap <= (referenceHeight * 1.1f).toInt() &&
            overlap >= 0.45f &&
            current.height.toLong() + candidate.height.toLong() <= maxHeight
    }

    private fun canJoinVertical(current: Bounds, candidate: Bounds, seed: Bounds): Boolean {
        val horizontalGap = when {
            candidate.left > current.right -> candidate.left - current.right
            current.left > candidate.right -> current.left - candidate.right
            else -> 0
        }
        val referenceWidth = seed.width.coerceAtLeast(1)
        val overlap = verticalOverlap(current, candidate)
        val maxWidth = referenceWidth.toLong() * 8L
        return horizontalGap >= -referenceWidth &&
            horizontalGap <= (referenceWidth * 1.1f).toInt() &&
            overlap >= 0.45f &&
            current.width.toLong() + candidate.width.toLong() <= maxWidth
    }

    private fun horizontalOverlap(a: Bounds, b: Bounds): Float {
        val overlap = (minOf(a.right, b.right) - maxOf(a.left, b.left)).coerceAtLeast(0)
        return overlap.toFloat() / minOf(a.width, b.width).coerceAtLeast(1)
    }

    private fun verticalOverlap(a: Bounds, b: Bounds): Float {
        val overlap = (minOf(a.bottom, b.bottom) - maxOf(a.top, b.top)).coerceAtLeast(0)
        return overlap.toFloat() / minOf(a.height, b.height).coerceAtLeast(1)
    }

    private fun isCjk(character: Char): Boolean =
        character in '\u3040'..'\u30ff' ||
            character in '\u3400'..'\u4dbf' ||
            character in '\u4e00'..'\u9fff' ||
            character in '\uf900'..'\ufaff' ||
            character in '\uac00'..'\ud7af'
}
