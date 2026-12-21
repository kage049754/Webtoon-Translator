package com.claude.webtoontranslator.service

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OverlayTextTokenPolicyTest {
    @Test
    fun detectsAllCoreCjkScripts() {
        assertTrue(OverlayTextTokenPolicy.containsCjk("漢字"))
        assertTrue(OverlayTextTokenPolicy.containsCjk("こんにちは"))
        assertTrue(OverlayTextTokenPolicy.containsCjk("カタカナ"))
        assertTrue(OverlayTextTokenPolicy.containsCjk("안녕하세요"))
    }

    @Test
    fun detectsSupplementaryHanIdeographs() {
        assertTrue(OverlayTextTokenPolicy.containsCjk("𠀀"))
    }

    @Test
    fun doesNotClassifyLatinOrEmojiAsCjk() {
        assertFalse(OverlayTextTokenPolicy.containsCjk("Hello 😀"))
    }

    @Test
    fun keepsSupplementaryCjkAndEmojiCodePointsIntact() {
        assertEquals(
            listOf("A", "𠀀", "😀", "B"),
            OverlayTextTokenPolicy.splitCodePoints("A𠀀😀B")
        )
    }

    @Test
    fun tokenizesCjkByCodePointAndPreservesSpaces() {
        assertEquals(
            listOf("こ", "ん", "に", "ち", "は", " ", "世", "界"),
            OverlayTextTokenPolicy.tokens("こんにちは 世界")
        )
    }

    @Test
    fun tokenizesLatinByWords() {
        assertEquals(
            listOf("hello", "world"),
            OverlayTextTokenPolicy.tokens("hello world")
        )
    }

    @Test
    fun handlesEmptyText() {
        assertEquals(emptyList<String>(), OverlayTextTokenPolicy.splitCodePoints(""))
    }
}
