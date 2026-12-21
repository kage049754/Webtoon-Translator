package com.claude.webtoontranslator.service

import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Exercises Android ICU's actual grapheme-boundary implementation on-device.
 * All strings are synthetic fixtures and remain in memory.
 */
@RunWith(AndroidJUnit4::class)
class OverlayTextGraphemeInstrumentationTest {
    @Test
    fun keepsCombiningMarksWithTheirBaseCharacter() {
        assertEquals(
            listOf("e\u0301", "x"),
            OverlayTextTokenPolicy.splitGraphemeClusters("e\u0301x")
        )
    }

    @Test
    fun keepsZeroWidthJoinerEmojiFamilyTogether() {
        val family = "👨‍👩‍👧‍👦"
        assertEquals(listOf(family, "!"), OverlayTextTokenPolicy.splitGraphemeClusters("$family!"))
    }

    @Test
    fun keepsRegionalIndicatorFlagTogether() {
        assertEquals(listOf("🇵🇭", "!"), OverlayTextTokenPolicy.splitGraphemeClusters("🇵🇭!"))
    }

    @Test
    fun keepsEmojiVariationSelectorTogether() {
        assertEquals(listOf("✈️", "!"), OverlayTextTokenPolicy.splitGraphemeClusters("✈️!"))
    }

    @Test
    fun keepsEmojiSkinToneModifierTogether() {
        assertEquals(listOf("👍🏽", "!"), OverlayTextTokenPolicy.splitGraphemeClusters("👍🏽!"))
    }

    @Test
    fun tokenizesCjkByGraphemeAndPreservesEmojiAndSpaces() {
        val family = "👨‍👩‍👧‍👦"
        assertEquals(
            listOf("こ", "ん", "に", "ち", "は", " ", family),
            OverlayTextTokenPolicy.tokens("こんにちは $family")
        )
    }

    @Test
    fun keepsSupplementaryHanIdeographsIntact() {
        assertEquals(
            listOf("𠀀"),
            OverlayTextTokenPolicy.splitGraphemeClusters("𠀀")
        )
    }
}
