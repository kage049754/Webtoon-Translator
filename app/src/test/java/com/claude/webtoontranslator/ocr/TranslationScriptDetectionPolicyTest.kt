package com.claude.webtoontranslator.ocr

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TranslationScriptDetectionPolicyTest {
    @Test fun japaneseKanaIdentifiesJapaneseEvenWithManyKanji() {
        assertEquals(
            "ja",
            TranslationScriptDetectionPolicy.detectLanguageCode("漢字漢字漢字かな")
        )
    }

    @Test fun hangulIdentifiesKorean() {
        assertEquals(
            "ko",
            TranslationScriptDetectionPolicy.detectLanguageCode("오늘은 좋은 날입니다")
        )
    }

    @Test fun mixedJapaneseAndKoreanScriptsRemainAmbiguous() {
        val text = "こんにちは 안녕하세요"
        assertTrue(TranslationScriptDetectionPolicy.hasMixedKanaAndHangul(text))
        assertNull(TranslationScriptDetectionPolicy.detectLanguageCode(text))
    }

    @Test fun hanOnlyTextRemainsAmbiguousBetweenChineseAndJapanese() {
        assertNull(TranslationScriptDetectionPolicy.detectLanguageCode("这是一个测试"))
        assertNull(TranslationScriptDetectionPolicy.detectLanguageCode("漢字漢字"))
    }

    @Test fun hanDominantTextIsFlaggedAsAmbiguousRatherThanDistinctive() {
        assertEquals(true, TranslationScriptDetectionPolicy.isHanDominantWithoutKanaOrHangul("这是一个测试"))
        assertEquals(true, TranslationScriptDetectionPolicy.isHanDominantWithoutKanaOrHangul("漢字漢字"))
        assertEquals(false, TranslationScriptDetectionPolicy.isHanDominantWithoutKanaOrHangul("漢字かな"))
        assertEquals(false, TranslationScriptDetectionPolicy.isHanDominantWithoutKanaOrHangul("Chapter 1 漢字"))
    }

    @Test fun latinTextDefersToLanguageIdentification() {
        assertNull(
            TranslationScriptDetectionPolicy.detectLanguageCode("Bonjour, comment allez-vous?")
        )
        assertNull(
            TranslationScriptDetectionPolicy.detectLanguageCode("¿Dónde está la biblioteca?")
        )
    }

    @Test fun punctuationAndDigitsDoNotClaimALanguage() {
        assertNull(
            TranslationScriptDetectionPolicy.detectLanguageCode("!? 12345 ...")
        )
    }

    @Test fun mixedLatinAndJapaneseUsesDistinctiveKana() {
        assertEquals(
            "ja",
            TranslationScriptDetectionPolicy.detectLanguageCode("Chapter 1 こんにちは")
        )
    }
}
