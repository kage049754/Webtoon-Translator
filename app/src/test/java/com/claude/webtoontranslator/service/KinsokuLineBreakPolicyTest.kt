package com.claude.webtoontranslator.service

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class KinsokuLineBreakPolicyTest {
    @Test
    fun closingPunctuationAndSmallKanaCannotStartALine() {
        listOf("、", "。", "」", "』", "）", "ゃ", "っ", "ァ", "ー", "ｬ", "ｰ").forEach { cluster ->
            assertFalse(KinsokuLineBreakPolicy.canBreakBetween("あ", cluster))
        }
    }

    @Test
    fun openingBracketsCannotEndALine() {
        listOf("「", "『", "（", "［", "〈", "《").forEach { cluster ->
            assertFalse(KinsokuLineBreakPolicy.canBreakBetween(cluster, "あ"))
        }
    }

    @Test
    fun detectsRenderedLinesThatViolateKinsoku() {
        assertTrue(KinsokuLineBreakPolicy.hasLineBreakViolation(listOf("あい", "ゅょ」")))
        assertTrue(KinsokuLineBreakPolicy.hasLineBreakViolation(listOf("あい「", "うえ")))
        assertFalse(KinsokuLineBreakPolicy.hasLineBreakViolation(listOf("「あ", "いう、", "え」")))
    }

    @Test
    fun ordinaryHiraganaBoundaryRemainsBreakable() {
        assertTrue(KinsokuLineBreakPolicy.canBreakBetween("あ", "い"))
    }

    @Test
    fun spacesDoNotHideProhibitedPunctuationAtEitherBoundary() {
        assertFalse(KinsokuLineBreakPolicy.canBreakBetween("「 ", "あ"))
        assertFalse(KinsokuLineBreakPolicy.canBreakBetween("あ ", "、"))
    }

    @Test
    fun movesSmallKanaWithItsBaseCharacter() {
        val clusters = listOf("あ", "い")
        val start = KinsokuLineBreakPolicy.carryStartForBreak(clusters, "ゃ")

        assertEquals(1, start)
        val line = clusters.take(start).joinToString("")
        val carried = clusters.drop(start).joinToString("") + "ゃ"
        assertEquals("あ", line)
        assertEquals("いゃ", carried)
        assertFalse(KinsokuLineBreakPolicy.hasLineEndViolation(line))
        assertFalse(KinsokuLineBreakPolicy.hasLineStartViolation(carried))
    }

    @Test
    fun carriesOpeningBracketAndFollowingTextAsOneUnbreakableSuffix() {
        val clusters = listOf("「", "あ")
        val start = KinsokuLineBreakPolicy.carryStartForBreak(clusters, "、")

        assertEquals(0, start)
    }

    @Test
    fun carriesPrecedingCharacterWithClosingPunctuation() {
        val clusters = listOf("あ", "い")
        val start = KinsokuLineBreakPolicy.carryStartForBreak(clusters, "、")

        assertEquals(1, start)
        assertEquals("あ", clusters.take(start).joinToString(""))
        assertEquals("い、", clusters.drop(start).joinToString("") + "、")
    }

    @Test
    fun emptyClustersAllowTheFirstTextCluster() {
        assertEquals(0, KinsokuLineBreakPolicy.carryStartForBreak(emptyList(), "あ"))
    }
}
