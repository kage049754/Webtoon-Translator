package com.claude.webtoontranslator.ocr

import java.util.Locale

/** Conservative page-language hint from independent OCR-region language estimates. */
internal object LanguageIdentificationPageConsensusPolicy {
    const val MIN_CONFIDENT_REGIONS = 2
    const val MIN_TOTAL_LETTERS = 16
    const val MIN_REGION_TOP_CONFIDENCE = 0.25f
    const val MIN_REGION_CONFIDENCE_MARGIN = 0.05f
    const val SHORT_REGION_MAX_LETTERS = 8
    const val SHORT_REGION_MIN_TOP_CONFIDENCE = 0.85f

    /** Short OCR fragments need much stronger evidence than longer dialogue. */
    fun minimumTopConfidenceForRegion(letterCount: Int): Float {
        require(letterCount >= 0)
        return if (letterCount <= SHORT_REGION_MAX_LETTERS) {
            SHORT_REGION_MIN_TOP_CONFIDENCE
        } else {
            MIN_REGION_TOP_CONFIDENCE
        }
    }

    data class Candidate(
        val languageCode: String,
        val letterCount: Int
    )

    /**
     * A page hint is safe only when at least two independent regions agree.
     * Any confident disagreement means the page may be multilingual.
     */
    fun select(candidates: Iterable<Candidate>): String? {
        val confident = candidates
            .filter { it.languageCode.isNotBlank() && it.letterCount >= LanguageIdentificationSamplePolicy.MIN_REGION_LETTERS_FOR_ID }
        if (confident.size < MIN_CONFIDENT_REGIONS) return null
        if (confident.sumOf { it.letterCount } < MIN_TOTAL_LETTERS) return null

        val languages = confident
            .map { it.languageCode.trim().lowercase(Locale.ROOT) }
            .distinct()
        return languages.singleOrNull()
    }
}
