package com.claude.webtoontranslator.ocr

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LanguageIdentificationPageConsensusPolicyTest {
    @Test fun requiresStrongerConfidenceForShortOcrRegions() {
        assertEquals(
            LanguageIdentificationPageConsensusPolicy.SHORT_REGION_MIN_TOP_CONFIDENCE,
            LanguageIdentificationPageConsensusPolicy.minimumTopConfidenceForRegion(8)
        )
        assertEquals(
            LanguageIdentificationPageConsensusPolicy.MIN_REGION_TOP_CONFIDENCE,
            LanguageIdentificationPageConsensusPolicy.minimumTopConfidenceForRegion(9)
        )
    }

    @Test fun returnsHintOnlyWhenIndependentRegionsAgree() {
        assertEquals(
            "es",
            LanguageIdentificationPageConsensusPolicy.select(
                listOf(
                    LanguageIdentificationPageConsensusPolicy.Candidate("es", 8),
                    LanguageIdentificationPageConsensusPolicy.Candidate("ES", 10)
                )
            )
        )
    }

    @Test fun refusesMixedLanguagePagesInsteadOfChoosingTheMajority() {
        assertNull(
            LanguageIdentificationPageConsensusPolicy.select(
                listOf(
                    LanguageIdentificationPageConsensusPolicy.Candidate("es", 20),
                    LanguageIdentificationPageConsensusPolicy.Candidate("es", 12),
                    LanguageIdentificationPageConsensusPolicy.Candidate("fr", 18)
                )
            )
        )
    }

    @Test fun refusesSingleRegionAndInsufficientCombinedEvidence() {
        assertNull(
            LanguageIdentificationPageConsensusPolicy.select(
                listOf(LanguageIdentificationPageConsensusPolicy.Candidate("es", 80))
            )
        )
        assertNull(
            LanguageIdentificationPageConsensusPolicy.select(
                listOf(
                    LanguageIdentificationPageConsensusPolicy.Candidate("es", 7),
                    LanguageIdentificationPageConsensusPolicy.Candidate("es", 8)
                )
            )
        )
    }

    @Test fun ignoresBlankAndTooShortCandidates() {
        assertNull(
            LanguageIdentificationPageConsensusPolicy.select(
                listOf(
                    LanguageIdentificationPageConsensusPolicy.Candidate(" ", 20),
                    LanguageIdentificationPageConsensusPolicy.Candidate("es", 3)
                )
            )
        )
    }

    @Test fun acceptsTwoShortIndependentRegionsWhenCombinedEvidenceIsSufficient() {
        assertEquals(
            "hi",
            LanguageIdentificationPageConsensusPolicy.select(
                listOf(
                    LanguageIdentificationPageConsensusPolicy.Candidate("hi", 5),
                    LanguageIdentificationPageConsensusPolicy.Candidate("hi", 11)
                )
            )
        )
    }
}
