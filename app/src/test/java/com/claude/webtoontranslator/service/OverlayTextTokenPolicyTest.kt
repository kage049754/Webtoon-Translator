package com.claude.webtoontranslator.service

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
    fun tokenizesLatinByWords() {
        assertTrue(OverlayTextTokenPolicy.tokens("hello world") == listOf("hello", "world"))
    }

    @Test
    fun handlesEmptyScriptDetection() {
        assertFalse(OverlayTextTokenPolicy.containsCjk(""))
    }

    @Test
    fun selectsTargetScriptLocaleForCjkLineBreaking() {
        assertTrue(OverlayTextTokenPolicy.lineBreakLanguageTag("こんにちは") == "ja-JP")
        assertTrue(OverlayTextTokenPolicy.lineBreakLanguageTag("안녕하세요") == "ko-KR")
        assertTrue(OverlayTextTokenPolicy.lineBreakLanguageTag("汉字") == "zh-CN")
        assertTrue(OverlayTextTokenPolicy.lineBreakLanguageTag("Hello 😀") == null)
    }
}
