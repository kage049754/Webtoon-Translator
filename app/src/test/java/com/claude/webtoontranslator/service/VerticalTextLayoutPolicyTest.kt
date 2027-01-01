package com.claude.webtoontranslator.service

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class VerticalTextLayoutPolicyTest {
    @Test
    fun wrapsLongTextIntoTopToBottomColumnsWithoutChangingReadingOrder() {
        val clusters = listOf("漢", "字", "👨‍👩‍👧‍👦", "が", "Ａ")
        val columns = VerticalTextLayoutPolicy.columns(clusters, rowsPerColumn = 2)

        assertEquals(
            listOf(
                listOf("漢", "字"),
                listOf("👨‍👩‍👧‍👦", "が"),
                listOf("Ａ")
            ),
            columns
        )
        assertEquals(clusters, columns.flatten())
        assertTrue(columns.all { it.size <= 2 })
    }

    @Test
    fun emptyTextProducesNoColumns() {
        assertTrue(VerticalTextLayoutPolicy.columns(emptyList(), 12).isEmpty())
    }

    @Test
    fun nonPositiveRowLimitFallsBackToOneClusterPerColumn() {
        val clusters = listOf("漢", "字", "語")
        assertEquals(
            listOf(listOf("漢"), listOf("字"), listOf("語")),
            VerticalTextLayoutPolicy.columns(clusters, 0)
        )
    }

    @Test
    fun shortTextStaysInASingleColumn() {
        val clusters = listOf("読", "み", "や", "す")
        assertEquals(listOf(clusters), VerticalTextLayoutPolicy.columns(clusters, 8))
    }
    @Test
    fun groupsAdjacentRotatedGraphemesIntoOneSidewaysRun() {
        val clusters = listOf("漢", "A", "B", "C", "。", "字")
        val runs = VerticalTextLayoutPolicy.groupRuns(clusters) { codePoint ->
            if (codePoint in 'A'.code..'Z'.code) {
                VerticalTextOrientation.ROTATED
            } else {
                VerticalTextOrientation.UPRIGHT
            }
        }

        assertEquals(
            listOf(
                VerticalTextRun("漢", VerticalTextOrientation.UPRIGHT),
                VerticalTextRun("ABC", VerticalTextOrientation.ROTATED),
                VerticalTextRun("。", VerticalTextOrientation.UPRIGHT),
                VerticalTextRun("字", VerticalTextOrientation.UPRIGHT)
            ),
            runs
        )
    }

    @Test
    fun preservesSpacesInsideRotatedLatinRuns() {
        val clusters = listOf("H", "e", "l", "l", "o", " ", "w", "o", "r", "l", "d")
        val runs = VerticalTextLayoutPolicy.groupRuns(clusters) {
            VerticalTextOrientation.ROTATED
        }

        assertEquals(
            listOf(VerticalTextRun("Hello world", VerticalTextOrientation.ROTATED)),
            runs
        )
    }

    @Test
    fun enclosingMarkMakesItsEntireGraphemeClusterUpright() {
        val runs = VerticalTextLayoutPolicy.groupRuns(listOf("A\u20DD")) {
            VerticalTextOrientation.ROTATED
        }

        assertEquals(
            listOf(VerticalTextRun("A\u20DD", VerticalTextOrientation.UPRIGHT)),
            runs
        )
    }

    @Test
    fun verticalColumnsKeepSmallKanaWithItsPrecedingCharacter() {
        val runs = listOf("あ", "い", "ゃ").map {
            VerticalTextRun(it, VerticalTextOrientation.UPRIGHT)
        }
        val columns = VerticalTextLayoutPolicy.packColumns(runs, 20f) { 10f }

        assertEquals(listOf(listOf("あ"), listOf("い", "ゃ")), columns.map { column ->
            column.runs.map { it.text }
        })
        assertTrue(columns.none { column ->
            column.runs.firstOrNull()?.text?.let { KinsokuLineBreakPolicy.hasLineStartViolation(it) } == true
        })
    }

    @Test
    fun verticalColumnsDoNotEndAnOpeningBracketWhenNoSafeBreakExists() {
        val runs = listOf("「", "あ", "、").map {
            VerticalTextRun(it, VerticalTextOrientation.UPRIGHT)
        }
        val columns = VerticalTextLayoutPolicy.packColumns(runs, 20f) { 10f }

        assertEquals(1, columns.size)
        assertEquals(listOf("「", "あ", "、"), columns.single().runs.map { it.text })
    }

    @Test
    fun packsCompleteRunsIntoTopToBottomColumnsWithoutSplitting() {
        val runs = listOf(
            VerticalTextRun("日", VerticalTextOrientation.UPRIGHT),
            VerticalTextRun("ABC", VerticalTextOrientation.ROTATED),
            VerticalTextRun("本", VerticalTextOrientation.UPRIGHT)
        )
        val columns = VerticalTextLayoutPolicy.packColumns(runs, maxExtent = 40f) { run ->
            if (run.orientation.usesRotatedGlyphs) run.text.length * 10f else 10f
        }

        assertEquals(2, columns.size)
        assertEquals(listOf(runs[0], runs[1]), columns[0].runs)
        assertEquals(listOf(runs[2]), columns[1].runs)
        assertEquals(runs, columns.flatMap { it.runs })
        assertTrue(columns.all { it.extent <= 40f })
    }

    @Test
    fun transformedUprightPunctuationUsesVerticalPresentationForms() {
        val runs = VerticalTextLayoutPolicy.groupRuns(listOf("、", "。", "！", "？")) {
            VerticalTextOrientation.TRANSFORMED_UPRIGHT
        }

        assertEquals(listOf("︑", "︒", "︕", "︖"), runs.map { it.renderText })
        assertTrue(runs.all { it.orientation == VerticalTextOrientation.TRANSFORMED_UPRIGHT })
        assertEquals(listOf("、", "。", "！", "？"), runs.map { it.text })
    }

    @Test
    fun transformedRotatedBracketsKeepTheirOrientationAndVerticalGlyphForms() {
        val runs = VerticalTextLayoutPolicy.groupRuns(listOf("「", "」", "『", "』")) {
            VerticalTextOrientation.TRANSFORMED_ROTATED
        }

        assertEquals(1, runs.size)
        assertEquals(VerticalTextOrientation.TRANSFORMED_ROTATED, runs.single().orientation)
        assertEquals("「」『』", runs.single().text)
        assertEquals("﹁﹂﹃﹄", runs.single().renderText)
    }

    @Test
    fun ordinaryRotatedRunsDoNotMergeWithTransformedRotatedRuns() {
        val runs = VerticalTextLayoutPolicy.groupRuns(listOf("A", "「", "B")) { codePoint ->
            if (codePoint == "「".codePointAt(0)) {
                VerticalTextOrientation.TRANSFORMED_ROTATED
            } else {
                VerticalTextOrientation.ROTATED
            }
        }

        assertEquals(
            listOf(
                VerticalTextRun("A", VerticalTextOrientation.ROTATED),
                VerticalTextRun("「", VerticalTextOrientation.TRANSFORMED_ROTATED, "﹁"),
                VerticalTextRun("B", VerticalTextOrientation.ROTATED)
            ),
            runs
        )
    }

}

    @Test
    fun transformedUprightPunctuationUsesVerticalPresentationForms() {
        val runs = VerticalTextLayoutPolicy.groupRuns(listOf("、", "。", "！", "？")) {
            VerticalTextOrientation.TRANSFORMED_UPRIGHT
        }

        assertEquals(listOf("︑", "︒", "︕", "︖"), runs.map { it.renderText })
        assertTrue(runs.all { it.orientation == VerticalTextOrientation.TRANSFORMED_UPRIGHT })
        assertEquals(listOf("、", "。", "！", "？"), runs.map { it.text })
    }

    @Test
    fun transformedRotatedBracketsKeepTheirOrientationAndVerticalGlyphForms() {
        val runs = VerticalTextLayoutPolicy.groupRuns(listOf("「", "」", "『", "』")) {
            VerticalTextOrientation.TRANSFORMED_ROTATED
        }

        assertEquals(1, runs.size)
        assertEquals(VerticalTextOrientation.TRANSFORMED_ROTATED, runs.single().orientation)
        assertEquals("「」『』", runs.single().text)
        assertEquals("﹁﹂﹃﹄", runs.single().renderText)
    }

    @Test
    fun ordinaryRotatedRunsDoNotMergeWithTransformedRotatedRuns() {
        val runs = VerticalTextLayoutPolicy.groupRuns(listOf("A", "「", "B")) { codePoint ->
            if (codePoint == "「".codePointAt(0)) {
                VerticalTextOrientation.TRANSFORMED_ROTATED
            } else {
                VerticalTextOrientation.ROTATED
            }
        }

        assertEquals(
            listOf(
                VerticalTextRun("A", VerticalTextOrientation.ROTATED),
                VerticalTextRun("「", VerticalTextOrientation.TRANSFORMED_ROTATED, "﹁"),
                VerticalTextRun("B", VerticalTextOrientation.ROTATED)
            ),
            runs
        )
    }
