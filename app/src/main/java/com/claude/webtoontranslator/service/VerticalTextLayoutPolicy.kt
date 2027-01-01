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
}

internal data class VerticalTextRun(
    /** Original text is retained for kinsoku decisions and semantic reading order. */
    val text: String,
    val orientation: VerticalTextOrientation,
    /** Unicode vertical presentation form used only for rendering. */
    val renderText: String = text
) {
    /** Rotate ordinary R characters and Tr characters lacking a mapped vertical glyph. */
    val usesRotatedGlyphs: Boolean
        get() = orientation == VerticalTextOrientation.ROTATED ||
            (orientation == VerticalTextOrientation.TRANSFORMED_ROTATED && renderText == text)
}

internal data class VerticalTextColumn(
    val runs: List<VerticalTextRun>,
    val extent: Float
)

/** Maps supported UAX #50 transformed punctuation to Unicode vertical presentation forms. */
internal object VerticalTextGlyphTransformPolicy {
    private val verticalForms = mapOf(
        0x3001 to 0xFE11, // IDEOGRAPHIC COMMA
        0xFF0C to 0xFE10, // FULLWIDTH COMMA
        0x3002 to 0xFE12, // IDEOGRAPHIC FULL STOP
        0xFF0E to 0xFE12, // FULLWIDTH FULL STOP
        0x0021 to 0xFE15, // EXCLAMATION MARK
        0xFF01 to 0xFE15, // FULLWIDTH EXCLAMATION MARK
        0x003F to 0xFE16, // QUESTION MARK
        0xFF1F to 0xFE16, // FULLWIDTH QUESTION MARK
        0x003A to 0xFE13, // COLON
        0xFF1A to 0xFE13, // FULLWIDTH COLON
        0x003B to 0xFE14, // SEMICOLON
        0xFF1B to 0xFE14, // FULLWIDTH SEMICOLON
        0x2026 to 0xFE19, // HORIZONTAL ELLIPSIS
        0x2014 to 0xFE31, // EM DASH
        0x2013 to 0xFE32, // EN DASH
        0x3008 to 0xFE3F, // LEFT ANGLE BRACKET
        0x3009 to 0xFE40, // RIGHT ANGLE BRACKET
        0x300A to 0xFE3D, // LEFT DOUBLE ANGLE BRACKET
        0x300B to 0xFE3E, // RIGHT DOUBLE ANGLE BRACKET
        0x300C to 0xFE41, // LEFT CORNER BRACKET
        0x300D to 0xFE42, // RIGHT CORNER BRACKET
        0x300E to 0xFE43, // LEFT WHITE CORNER BRACKET
        0x300F to 0xFE44, // RIGHT WHITE CORNER BRACKET
        0x3010 to 0xFE3B, // LEFT BLACK LENTICULAR BRACKET
        0x3011 to 0xFE3C, // RIGHT BLACK LENTICULAR BRACKET
        0x3014 to 0xFE39, // LEFT TORTOISE SHELL BRACKET
        0x3015 to 0xFE3A, // RIGHT TORTOISE SHELL BRACKET
        0x3016 to 0xFE17, // LEFT WHITE LENTICULAR BRACKET
        0x3017 to 0xFE18, // RIGHT WHITE LENTICULAR BRACKET
        0x301A to 0xFE47, // LEFT WHITE SQUARE BRACKET
        0x301B to 0xFE48, // RIGHT WHITE SQUARE BRACKET
        0xFF08 to 0xFE35, // FULLWIDTH LEFT PARENTHESIS
        0xFF09 to 0xFE36, // FULLWIDTH RIGHT PARENTHESIS
        0xFF3B to 0xFE47, // FULLWIDTH LEFT SQUARE BRACKET
        0xFF3D to 0xFE48, // FULLWIDTH RIGHT SQUARE BRACKET
        0xFF5B to 0xFE37, // FULLWIDTH LEFT CURLY BRACKET
        0xFF5D to 0xFE38, // FULLWIDTH RIGHT CURLY BRACKET
        0xFF3F to 0xFE33, // FULLWIDTH LOW LINE
        0xFE59 to 0xFE35, // SMALL LEFT PARENTHESIS
        0xFE5A to 0xFE36, // SMALL RIGHT PARENTHESIS
        0xFE5B to 0xFE37, // SMALL LEFT CURLY BRACKET
        0xFE5C to 0xFE38, // SMALL RIGHT CURLY BRACKET
        0xFE5D to 0xFE39, // SMALL LEFT TORTOISE SHELL BRACKET
        0xFE5E to 0xFE3A  // SMALL RIGHT TORTOISE SHELL BRACKET
    )

    fun transform(cluster: String, orientation: VerticalTextOrientation): String {
        if (
            orientation != VerticalTextOrientation.TRANSFORMED_UPRIGHT &&
            orientation != VerticalTextOrientation.TRANSFORMED_ROTATED
        ) return cluster
        if (cluster.codePointCount(0, cluster.length) != 1) return cluster

        val verticalCodePoint = verticalForms[cluster.codePointAt(0)] ?: return cluster
        return String(Character.toChars(verticalCodePoint))
    }
}

internal object VerticalTextLayoutPolicy {
    fun groupRuns(
        clusters: List<String>,
        orientationForCodePoint: (Int) -> VerticalTextOrientation
    ): List<VerticalTextRun> {
        if (clusters.isEmpty()) return emptyList()

        val runs = mutableListOf<VerticalTextRun>()
        val rotatedText = StringBuilder()
        val rotatedRenderText = StringBuilder()
        var rotatedOrientation: VerticalTextOrientation? = null

        fun flushRotated() {
            val orientation = rotatedOrientation ?: return
            if (rotatedText.isNotEmpty()) {
                runs += VerticalTextRun(
                    text = rotatedText.toString(),
                    orientation = orientation,
                    renderText = rotatedRenderText.toString()
                )
            }
            rotatedText.setLength(0)
            rotatedRenderText.setLength(0)
            rotatedOrientation = null
        }

        clusters.forEach { cluster ->
            if (cluster.isEmpty()) return@forEach
            val orientation = orientationForCluster(cluster, orientationForCodePoint)
            val renderText = VerticalTextGlyphTransformPolicy.transform(cluster, orientation)
            val needsRotatedFallback =
                orientation == VerticalTextOrientation.ROTATED ||
                    (orientation == VerticalTextOrientation.TRANSFORMED_ROTATED && renderText == cluster)
            if (needsRotatedFallback) {
                if (rotatedOrientation != null && rotatedOrientation != orientation) {
                    flushRotated()
                }
                rotatedOrientation = orientation
                rotatedText.append(cluster)
                rotatedRenderText.append(renderText)
            } else {
                flushRotated()
                runs += VerticalTextRun(
                    text = cluster,
                    orientation = orientation,
                    renderText = renderText
                )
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
