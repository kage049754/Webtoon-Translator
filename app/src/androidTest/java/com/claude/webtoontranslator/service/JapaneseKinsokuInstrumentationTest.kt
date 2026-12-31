package com.claude.webtoontranslator.service

import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class JapaneseKinsokuInstrumentationTest {
    @Test
    fun japaneseIcuProvidesLineBreakUnitsWithoutSeparatingGraphemes() {
        val text = "「こんにちは、せかいです。」"
        val units = OverlayTextTokenPolicy.lineBreakTokens(text)

        assertEquals(text, units.joinToString(""))
        assertTrue(units.isNotEmpty())
        for (index in 0 until units.lastIndex) {
            val left = OverlayTextTokenPolicy.splitGraphemeClusters(units[index]).last()
            val right = OverlayTextTokenPolicy.splitGraphemeClusters(units[index + 1]).first()
            assertTrue(KinsokuLineBreakPolicy.canBreakBetween(left, right))
        }
    }

    @Test
    fun oversizedJapaneseTextNeverCreatesKinsokuForbiddenBoundaries() {
        val text = "「あいうえお、かきくけこ。さしすせそ」"
        val units = OverlayTextTokenPolicy.lineBreakTokens(text)
        assertEquals(text, units.joinToString(""))

        units.forEach { unit ->
            assertFalse(KinsokuLineBreakPolicy.hasLineStartViolation(unit))
            assertFalse(KinsokuLineBreakPolicy.hasLineEndViolation(unit))
        }
    }
}
