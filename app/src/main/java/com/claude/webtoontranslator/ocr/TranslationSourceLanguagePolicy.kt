package com.claude.webtoontranslator.ocr

/** Chooses the safest language signal for one OCR region within a page. */
internal object TranslationSourceLanguagePolicy {
    fun resolve(
        text: String,
        scriptLanguage: String?,
        pageLanguageHint: String?,
        lineLanguageGuess: String?,
        sourceLanguageOverride: String? = null
    ): String? {
        // A user-selected language is the strongest signal for this scan/session.
        if (!sourceLanguageOverride.isNullOrBlank()) return sourceLanguageOverride

        // Clear script ranges (Kana and Hangul) must win over a misleading
        // statistical guess such as "en" from a short line.
        if (!scriptLanguage.isNullOrBlank()) return scriptLanguage

        return if (LanguageIdentificationSamplePolicy.shouldUsePageHint(text)) {
            pageLanguageHint ?: lineLanguageGuess
        } else {
            lineLanguageGuess ?: pageLanguageHint
        }
    }
}
