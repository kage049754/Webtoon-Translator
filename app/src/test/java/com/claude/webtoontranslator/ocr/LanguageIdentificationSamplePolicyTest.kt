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

    @Test fun samplesMultipleRegionsInsteadOfLettingFirstLongBlockDominate() {
        val first = "A".repeat(180)
        val second = "Bonjour, comment allez-vous?"
        val third = "¿Cómo estás hoy?"

        val sample = LanguageIdentificationSamplePolicy.buildSample(
            listOf(first, second, third)
        )

        assertTrue(sample.contains("A".repeat(60)))
        assertTrue(sample.contains("Bonjour"))
        assertTrue(sample.contains("¿Cómo"))
        assertTrue(sample.length <= LanguageIdentificationSamplePolicy.MAX_SAMPLE_CHARACTERS)
    }

    @Test fun ignoresRegionsAfterTheBoundedSampleBlockCount() {
        val sample = LanguageIdentificationSamplePolicy.buildSample(
            (1..20).map { "region$it" }
        )

        assertTrue(sample.contains("region1"))
        assertTrue(sample.contains("region12"))
        assertFalse(sample.contains("region13"))
        assertTrue(sample.length <= LanguageIdentificationSamplePolicy.MAX_SAMPLE_CHARACTERS)
    }

    @Test fun doesNotSplitSupplementaryUnicodeCharactersAtSampleBoundary() {
        val emoji = "\uD83D\uDE03"
        val sample = LanguageIdentificationSamplePolicy.buildSample(
            listOf("a".repeat(198) + emoji)
        )

        assertTrue(sample.length <= LanguageIdentificationSamplePolicy.MAX_SAMPLE_CHARACTERS)
        assertFalse(sample.last().isHighSurrogate())
    }

    @Test fun buildsIndependentNormalizedRegionSamplesWithoutConcatenatingLanguages() {
        assertEquals(
            listOf("Hola mundo", "Bonjour tout le monde"),
            LanguageIdentificationSamplePolicy.buildRegionSamples(
                listOf("  Hola\\n mundo ", "!? 123", "Bonjour\\t tout le monde")
            )
        )
    }

    @Test fun boundsRegionRequestsAndSamplesAcrossTheWholePage() {
        val regions = (1..10).map { "region number $it" }
        val samples = LanguageIdentificationSamplePolicy.buildRegionSamples(regions)

        assertEquals(LanguageIdentificationSamplePolicy.MAX_PAGE_CONTEXT_REGIONS, samples.size)
        assertEquals("region number 1", samples.first())
        assertEquals("region number 10", samples.last())
        assertTrue(samples.contains("region number 4"))
        assertTrue(samples.contains("region number 6"))
    }

    @Test fun truncatesEachRegionIndependentlyWithoutSplittingSurrogatePairs() {
        val emoji = "\\uD83D\\uDE03"
        val samples = LanguageIdentificationSamplePolicy.buildRegionSamples(
            listOf("a".repeat(199) + emoji)
        )

        assertEquals(1, samples.size)
        assertTrue(samples.single().length <= LanguageIdentificationSamplePolicy.MAX_REGION_CHARACTERS)
        assertFalse(samples.single().last().isHighSurrogate())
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
