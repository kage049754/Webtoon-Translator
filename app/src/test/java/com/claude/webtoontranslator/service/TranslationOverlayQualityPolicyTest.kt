package com.claude.webtoontranslator.service

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TranslationOverlayQualityPolicyTest {
    @Test fun acceptsShortDevanagariTranslationsWithVowelSignsAndVirama() {
        assertTrue(TranslationOverlayQualityPolicy.isUsable("Hello", "हैं"))
        assertTrue(TranslationOverlayQualityPolicy.isUsable("Hello", "क्यों"))
        assertTrue(TranslationOverlayQualityPolicy.isUsable("Hello", "स्त्री"))
    }

    @Test fun acceptsCjkAndLatinTranslations() {
        assertTrue(TranslationOverlayQualityPolicy.isUsable("Hello", "ありがとう"))
        assertTrue(TranslationOverlayQualityPolicy.isUsable("Hello", "你好"))
        assertTrue(TranslationOverlayQualityPolicy.isUsable("Hola", "Hello"))
    }

    @Test fun rejectsBlankUnchangedAndPunctuationOnlyResults() {
        assertFalse(TranslationOverlayQualityPolicy.isUsable("Hello", null))
        assertFalse(TranslationOverlayQualityPolicy.isUsable("Hello", "   "))
        assertFalse(TranslationOverlayQualityPolicy.isUsable("Hello", "Hello"))
        assertFalse(TranslationOverlayQualityPolicy.isUsable("Hello", "!!!???"))
    }

    @Test fun rejectsImplausiblyExpandedResults() {
        assertFalse(TranslationOverlayQualityPolicy.isUsable("Hi", "x".repeat(100)))
    }

    @Test fun rejectsSourcesWithoutLetters() {
        assertFalse(TranslationOverlayQualityPolicy.isUsable("123!!!", "Hello"))
    }
}
