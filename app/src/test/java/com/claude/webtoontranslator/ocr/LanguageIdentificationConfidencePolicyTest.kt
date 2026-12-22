package com.claude.webtoontranslator.ocr

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LanguageIdentificationConfidencePolicyTest {
    @Test fun choosesClearTopLanguage() {
        assertEquals(
            "es",
            LanguageIdentificationConfidencePolicy.select(
                listOf(
                    LanguageIdentificationConfidencePolicy.Candidate("es", 0.82f),
                    LanguageIdentificationConfidencePolicy.Candidate("en", 0.10f),
                    LanguageIdentificationConfidencePolicy.Candidate("pt", 0.04f)
                )
            )
        )
    }

    @Test fun refusesCloseEnglishAndNonEnglishCandidates() {
        assertNull(
            LanguageIdentificationConfidencePolicy.select(
                listOf(
                    LanguageIdentificationConfidencePolicy.Candidate("en", 0.52f),
                    LanguageIdentificationConfidencePolicy.Candidate("fr", 0.44f),
                    LanguageIdentificationConfidencePolicy.Candidate("ca", 0.03f)
                )
            )
        )
    }

    @Test fun refusesLowConfidenceSingleCandidate() {
        assertNull(
            LanguageIdentificationConfidencePolicy.select(
                listOf(LanguageIdentificationConfidencePolicy.Candidate("es", 0.31f))
            )
        )
    }

    @Test fun refusesUndeterminedAndInvalidScores() {
        assertNull(
            LanguageIdentificationConfidencePolicy.select(
                listOf(LanguageIdentificationConfidencePolicy.Candidate("und", 1f))
            )
        )
        assertNull(
            LanguageIdentificationConfidencePolicy.select(
                listOf(LanguageIdentificationConfidencePolicy.Candidate("fr", Float.NaN))
            )
        )
    }

    @Test fun acceptsLowerConfidenceRegionVoteOnlyWithClearMargin() {
        assertEquals(
            "fil",
            LanguageIdentificationConfidencePolicy.select(
                listOf(
                    LanguageIdentificationConfidencePolicy.Candidate("fil", 0.38f),
                    LanguageIdentificationConfidencePolicy.Candidate("en", 0.30f)
                ),
                minTopConfidence = LanguageIdentificationPageConsensusPolicy.MIN_REGION_TOP_CONFIDENCE,
                minConfidenceMargin = LanguageIdentificationPageConsensusPolicy.MIN_REGION_CONFIDENCE_MARGIN
            )
        )
        assertNull(
            LanguageIdentificationConfidencePolicy.select(
                listOf(
                    LanguageIdentificationConfidencePolicy.Candidate("fil", 0.38f),
                    LanguageIdentificationConfidencePolicy.Candidate("en", 0.35f)
                ),
                minTopConfidence = LanguageIdentificationPageConsensusPolicy.MIN_REGION_TOP_CONFIDENCE,
                minConfidenceMargin = LanguageIdentificationPageConsensusPolicy.MIN_REGION_CONFIDENCE_MARGIN
            )
        )
    }

    @Test fun acceptsSingleCandidateAboveThreshold() {
        assertEquals(
            "fil",
            LanguageIdentificationConfidencePolicy.select(
                listOf(LanguageIdentificationConfidencePolicy.Candidate("fil", 0.71f))
            )
        )
    }
}
