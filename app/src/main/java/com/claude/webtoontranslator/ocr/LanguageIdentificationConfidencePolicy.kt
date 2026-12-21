package com.claude.webtoontranslator.ocr

/** Pure confidence selection for ML Kit's possible-language distribution. */
internal object LanguageIdentificationConfidencePolicy {
    const val MIN_TOP_CONFIDENCE = 0.50f
    const val MIN_CONFIDENCE_MARGIN = 0.12f

    data class Candidate(
        val languageTag: String,
        val confidence: Float
    )

    /**
     * Avoids false certainty when ML Kit's first choice is only marginally
     * ahead of another language (for example en 0.52 vs fr 0.44).
     */
    fun select(
        candidates: Iterable<Candidate>,
        minTopConfidence: Float = MIN_TOP_CONFIDENCE,
        minConfidenceMargin: Float = MIN_CONFIDENCE_MARGIN
    ): String? {
        require(minTopConfidence in 0f..1f)
        require(minConfidenceMargin in 0f..1f)

        val ranked = candidates
            .asSequence()
            .filter { it.languageTag.isNotBlank() }
            .filterNot { it.languageTag.equals("und", ignoreCase = true) }
            .filter { it.confidence.isFinite() && it.confidence in 0f..1f }
            .sortedByDescending { it.confidence }
            .toList()

        val best = ranked.firstOrNull() ?: return null
        if (best.confidence < minTopConfidence) return null

        val second = ranked.getOrNull(1)
        if (second != null && best.confidence - second.confidence < minConfidenceMargin) {
            return null
        }
        return best.languageTag
    }
}
