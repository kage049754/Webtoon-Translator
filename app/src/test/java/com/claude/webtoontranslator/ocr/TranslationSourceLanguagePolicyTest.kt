package com.claude.webtoontranslator.ocr

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TranslationSourceLanguagePolicyTest {
    @Test fun distinctiveScriptOverridesIncorrectEnglishGuess() {
        assertEquals(
            "ko",
            TranslationSourceLanguagePolicy.resolve(
                text = "안녕",
                scriptLanguage = "ko",
                pageLanguageHint = "en",
                lineLanguageGuess = "en"
            )
        )
        assertEquals(
            "ja",
            TranslationSourceLanguagePolicy.resolve(
                text = "こんにちは",
                scriptLanguage = "ja",
                pageLanguageHint = "en",
                lineLanguageGuess = "en"
            )
        )
    }

    @Test fun shortLatinBubbleUsesPageContextOverLineGuess() {
        assertEquals(
            "es",
            TranslationSourceLanguagePolicy.resolve(
                text = "hola",
                scriptLanguage = null,
                pageLanguageHint = "es",
                lineLanguageGuess = "en"
            )
        )
    }

    @Test fun longerLatinLineUsesItsOwnLanguageGuess() {
        assertEquals(
            "fr",
            TranslationSourceLanguagePolicy.resolve(
                text = "Bonjour, comment allez-vous aujourd'hui?",
                scriptLanguage = null,
                pageLanguageHint = "es",
                lineLanguageGuess = "fr"
            )
        )
    }

    @Test fun hanDominantTextNeverAcceptsEnglishAsItsSourceLanguage() {
        assertNull(
            TranslationSourceLanguagePolicy.resolve(
                text = "这是一个测试",
                scriptLanguage = null,
                pageLanguageHint = "en",
                lineLanguageGuess = "en"
            )
        )
    }

    @Test fun hanDominantPageSampleDoesNotExposeEnglishAsDetectedLanguage() {
        assertNull(TranslationSourceLanguagePolicy.resolvePageHint("这是一个测试", "en"))
        assertEquals("zh", TranslationSourceLanguagePolicy.resolvePageHint("这是一个测试", "zh"))
        assertEquals("es", TranslationSourceLanguagePolicy.resolvePageHint("Hola, ¿cómo estás?", "es"))
    }

    @Test fun hanDominantTextCanUseAConfidentNonEnglishPageSignal() {
        assertEquals(
            "zh",
            TranslationSourceLanguagePolicy.resolve(
                text = "这是一个测试",
                scriptLanguage = null,
                pageLanguageHint = "zh",
                lineLanguageGuess = "en"
            )
        )
    }

    @Test fun explicitSourceLanguageOverrideWinsOverEnglishAndConflictingScriptSignals() {
        assertEquals(
            "zh",
            TranslationSourceLanguagePolicy.resolve(
                text = "这是一个测试",
                scriptLanguage = null,
                pageLanguageHint = "en",
                lineLanguageGuess = "en",
                sourceLanguageOverride = "zh"
            )
        )
        assertEquals(
            "zh",
            TranslationSourceLanguagePolicy.resolve(
                text = "こんにちは",
                scriptLanguage = "ja",
                pageLanguageHint = "ja",
                lineLanguageGuess = "ja",
                sourceLanguageOverride = "zh"
            )
        )
    }

    @Test fun mixedKanaAndHangulRegionDoesNotBorrowEitherPageHint() {
        assertNull(
            TranslationSourceLanguagePolicy.resolve(
                text = "こんにちは 안녕하세요",
                scriptLanguage = null,
                pageLanguageHint = "ja",
                lineLanguageGuess = "ko"
            )
        )
    }

    @Test fun missingSignalsRemainUndetermined() {
        assertNull(
            TranslationSourceLanguagePolicy.resolve(
                text = "!? 123",
                scriptLanguage = null,
                pageLanguageHint = null,
                lineLanguageGuess = null
            )
        )
    }
}
