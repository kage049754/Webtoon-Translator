package com.claude.webtoontranslator.ocr

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OcrTextSanitizerTest {
    @Test fun normalizeRemovesNullAndCollapsesWhitespace() {
        assertEquals("Hello world", OcrTextSanitizer.normalize("\u0000  Hello\n\t world  "))
    }

    @Test fun keepsMeaningfulSingleCjkCharacters() {
        assertTrue(OcrTextSanitizer.isPlausibleText("あ"))
        assertTrue(OcrTextSanitizer.isPlausibleText("한"))
        assertTrue(OcrTextSanitizer.isPlausibleText("你"))
        assertTrue(OcrTextSanitizer.isPlausibleText("न"))
    }

    @Test fun keepsDevanagariWordsWithCombiningVowelSignsAndVirama() {
        assertTrue(OcrTextSanitizer.isPlausibleText("हैं"))
        assertTrue(OcrTextSanitizer.isPlausibleText("क्यों"))
        assertTrue(OcrTextSanitizer.isPlausibleText("स्त्री"))
        assertFalse(OcrTextSanitizer.isPlausibleText("\\u093f"))
    }

    @Test fun rejectsIsolatedLatinNoiseButKeepsCommonWords() {
        assertFalse(OcrTextSanitizer.isPlausibleText("x"))
        assertTrue(OcrTextSanitizer.isPlausibleText("I"))
        assertTrue(OcrTextSanitizer.isPlausibleText("A"))
        assertTrue(OcrTextSanitizer.isPlausibleText("Hello"))
    }

    @Test fun rejectsPunctuationOnlyAndSymbolHeavyResults() {
        assertFalse(OcrTextSanitizer.isPlausibleText("!?…"))
        assertFalse(OcrTextSanitizer.isPlausibleText("a!!!b"))
    }

    @Test fun rejectsDigitDominatedOcrNoise() {
        assertFalse(OcrTextSanitizer.isPlausibleText("123abc"))
        assertTrue(OcrTextSanitizer.isPlausibleText("Chapter 12"))
    }

    @Test fun detectsJapaneseKoreanAndChineseScripts() {
        assertTrue(OcrTextSanitizer.containsTargetScript("今日は"))
        assertTrue(OcrTextSanitizer.containsTargetScript("안녕하세요"))
        assertTrue(OcrTextSanitizer.containsTargetScript("你好"))
        assertTrue(OcrTextSanitizer.containsTargetScript("नमस्ते"))
        assertFalse(OcrTextSanitizer.containsTargetScript("Hello world"))
    }
}
