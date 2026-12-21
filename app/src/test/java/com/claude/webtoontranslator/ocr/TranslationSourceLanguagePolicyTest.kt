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

    @Test fun explicitSessionOverrideWinsOverEveryAutomaticSignal() {
        assertEquals(
            "tl",
            TranslationSourceLanguagePolicy.resolve(
                text = "Hello, how are you?",
                scriptLanguage = null,
                pageLanguageHint = "en",
                lineLanguageGuess = "en",
                sourceLanguageOverride = "tl"
            )
        )
        assertEquals(
            "es",
            TranslationSourceLanguagePolicy.resolve(
                text = "こんにちは",
                scriptLanguage = "ja",
                pageLanguageHint = "ja",
                lineLanguageGuess = "ja",
                sourceLanguageOverride = "es"
            )
        )
    }

    @Test fun blankOverrideDoesNotChangeAutomaticDetection() {
        assertEquals(
            "fr",
            TranslationSourceLanguagePolicy.resolve(
                text = "Bonjour, comment allez-vous aujourd’hui? Je suis heureux de vous voir.",
                scriptLanguage = null,
                pageLanguageHint = "es",
                lineLanguageGuess = "fr",
                sourceLanguageOverride = " "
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
