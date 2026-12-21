package com.claude.webtoontranslator.ocr

/** Chooses the safest language signal for one OCR region within a page. */
internal object TranslationSourceLanguagePolicy {
    fun resolve(
        text: String,
        scriptLanguage: String?,
        pageLanguageHint: String?,
        lineLanguageGuess: String?
    ): String? {
        // Clear script ranges (Kana, Hangul, Han) must win over a misleading
        // statistical guess such as "en" from a short line.
        if (!scriptLanguage.isNullOrBlank()) return scriptLanguage

        return if (LanguageIdentificationSamplePolicy.shouldUsePageHint(text)) {
            pageLanguageHint ?: lineLanguageGuess
        } else {
            lineLanguageGuess ?: pageLanguageHint
        }
    }
}
