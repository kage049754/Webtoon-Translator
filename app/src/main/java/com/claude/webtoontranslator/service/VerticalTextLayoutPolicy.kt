package com.claude.webtoontranslator.service

/**
 * Unicode-aware layout primitives for vertical CJK text.
 *
 * Vertical orientation is applied per grapheme cluster. Adjacent rotated
 * clusters are grouped so Latin words and digit sequences remain horizontal
 * runs turned 90 degrees, rather than becoming a stack of sideways letters.
 */
internal enum class VerticalTextOrientation {
    ROTATED,
    TRANSFORMED_ROTATED,
    TRANSFORMED_UPRIGHT,
    UPRIGHT;

    val usesRotatedGlyphs: Boolean
        get() = this == ROTATED || this == TRANSFORMED_ROTATED
}

internal data class VerticalTextRun(
    val text: String,
    val orientation: VerticalTextOrientation
)

internal data class VerticalTextColumn(
    val runs: List<VerticalTextRun>,
    val extent: Float
)

internal object VerticalTextLayoutPolicy {
    fun groupRuns(
        clusters: List<String>,
        orientationForCodePoint: (Int) -> VerticalTextOrientation
    ): List<VerticalTextRun> {
        if (clusters.isEmpty()) return emptyList()

        val runs = mutableListOf<VerticalTextRun>()
        val rotatedText = StringBuilder()

        fun flushRotated() {
            if (rotatedText.isNotEmpty()) {
                runs += VerticalTextRun(
                    rotatedText.toString(),
                    VerticalTextOrientation.ROTATED
                )
                rotatedText.setLength(0)
            }
        }

        clusters.forEach { cluster ->
            if (cluster.isEmpty()) return@forEach
            val orientation = orientationForCluster(cluster, orientationForCodePoint)
            if (orientation.usesRotatedGlyphs) {
                rotatedText.append(cluster)
            } else {
                flushRotated()
                runs += VerticalTextRun(cluster, orientation)
            }
        }
        flushRotated()
        return runs
    }

    /**
     * UAX #50 applies orientation to the whole grapheme cluster. If an
     * enclosing mark occurs inside a cluster, the cluster is upright.
     */
    private fun orientationForCluster(
        cluster: String,
        orientationForCodePoint: (Int) -> VerticalTextOrientation
    ): VerticalTextOrientation {
        var offset = 0
        while (offset < cluster.length) {
            val codePoint = cluster.codePointAt(offset)
            if (Character.getType(codePoint) == Character.ENCLOSING_MARK.toInt()) {
                return VerticalTextOrientation.UPRIGHT
            }
            offset += Character.charCount(codePoint)
        }
        return orientationForCodePoint(cluster.codePointAt(0))
    }

    /** Pack complete runs top-to-bottom; a run is never split across columns. */
    fun packColumns(
        runs: List<VerticalTextRun>,
        maxExtent: Float,
        extentForRun: (VerticalTextRun) -> Float
    ): List<VerticalTextColumn> {
        if (runs.isEmpty()) return emptyList()

        val limit = maxExtent.coerceAtLeast(0f)
        val columns = mutableListOf<VerticalTextColumn>()
        var currentRuns = mutableListOf<VerticalTextRun>()
        var currentExtent = 0f

        runs.forEach { run ->
            val runExtent = extentForRun(run).coerceAtLeast(0f)
            if (currentRuns.isNotEmpty() && currentExtent + runExtent > limit) {
                val carryStart = KinsokuLineBreakPolicy.carryStartForBreak(
                    currentRuns.map { it.text },
                    run.text
                )
                when {
                    carryStart == currentRuns.size -> {
                        columns += VerticalTextColumn(currentRuns.toList(), currentExtent)
                        currentRuns = mutableListOf()
                        currentExtent = 0f
                    }
                    carryStart > 0 -> {
                        val prefix = currentRuns.take(carryStart)
                        var prefixExtent = 0f
                        prefix.forEach { prefixExtent += extentForRun(it).coerceAtLeast(0f) }
                        columns += VerticalTextColumn(prefix, prefixExtent)
                        currentRuns = currentRuns.drop(carryStart).toMutableList()
                        currentExtent = 0f
                        currentRuns.forEach { currentExtent += extentForRun(it).coerceAtLeast(0f) }
                    }
                    // No legal boundary exists in this suffix. Keep it intact
                    // and let font fitting reduce the run size rather than
                    // putting a small kana/closer at the top of the next column.
                    else -> Unit
                }
            }
            currentRuns += run
            currentExtent += runExtent
        }

        if (currentRuns.isNotEmpty()) {
            columns += VerticalTextColumn(currentRuns.toList(), currentExtent)
        }
        return columns
    }

    /** Compatibility helper for code/tests that need fixed-row cluster columns. */
    fun columns(clusters: List<String>, rowsPerColumn: Int): List<List<String>> {
        if (clusters.isEmpty()) return emptyList()
        return clusters.chunked(rowsPerColumn.coerceAtLeast(1))
    }
}
