package com.claude.webtoontranslator.ocr

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LanguageIdentificationSamplePolicyTest {
    @Test fun combinesShortDialogueRegionsForPageContext() {
        assertEquals(
            "Hola. ¿Cómo estás? Estoy bien, gracias.",
            LanguageIdentificationSamplePolicy.buildSample(
                listOf("Hola.", "¿Cómo estás?", "Estoy bien, gracias.")
            )
        )
    }

    @Test fun stripsControlCharactersAndSkipsNonTextNoise() {
        assertEquals(
            "こんにちは Hello",
            LanguageIdentificationSamplePolicy.buildSample(
                listOf("!? 123", "\u0000こんにちは", "  Hello  ")
            )
        )
    }

    @Test fun capsSampleAtMlKitInputLimit() {
        val sample = LanguageIdentificationSamplePolicy.buildSample(
            listOf("a".repeat(240))
        )
        assertEquals(LanguageIdentificationSamplePolicy.MAX_SAMPLE_CHARACTERS, sample.length)
    }

    @Test fun shortLinesUsePageContextButLongLinesCanIdentifyIndependently() {
        assertTrue(LanguageIdentificationSamplePolicy.shouldUsePageHint("hola"))
        assertTrue(LanguageIdentificationSamplePolicy.shouldUsePageHint("¿Dónde estás?"))
        assertFalse(LanguageIdentificationSamplePolicy.shouldUsePageHint("This is a complete sentence with enough language context."))
    }

    @Test fun emptyAndPunctuationOnlyPagesProduceNoSample() {
        assertEquals("", LanguageIdentificationSamplePolicy.buildSample(listOf("", "!? 123", "   ")))
        assertFalse(LanguageIdentificationSamplePolicy.shouldUsePageHint("!? 123"))
    }
}
