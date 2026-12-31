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
}
