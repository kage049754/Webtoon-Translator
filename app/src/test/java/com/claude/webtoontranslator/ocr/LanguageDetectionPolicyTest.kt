package com.claude.webtoontranslator.ocr

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LanguageDetectionPolicyTest {
    @Test fun kanaAndHangulOverrideAnIncorrectLatinPrediction() {
        assertEquals("ja", LanguageDetectionPolicy.resolve("auto", "en", "ja"))
        assertEquals("ko", LanguageDetectionPolicy.resolve("auto", "en", "ko"))
    }

    @Test fun hanOnlyTextRequiresChineseOrJapaneseEvidence() {
        assertEquals("zh", LanguageDetectionPolicy.resolve("auto", "zh-CN", "zh"))
        assertEquals("ja", LanguageDetectionPolicy.resolve("auto", "ja-JP", "zh"))
        assertNull(LanguageDetectionPolicy.resolve("auto", "en", "zh"))
        assertNull(LanguageDetectionPolicy.resolve("auto", "und", "zh"))
    }

    @Test fun latinTextUsesTheIdentifierAndExplicitHintWins() {
        assertEquals("fr", LanguageDetectionPolicy.resolve("auto", "fr-FR", null))
        assertNull(LanguageDetectionPolicy.resolve("auto", "und", null))
        assertEquals("ja", LanguageDetectionPolicy.resolve("ja", "en", "ko"))
    }
}
