package com.claude.webtoontranslator.ocr

/** Chooses the safest language signal for one OCR region within a page. */
internal object TranslationSourceLanguagePolicy {
    /** Reject a false English page label when the OCR sample is Han-dominant. */
    fun resolvePageHint(text: String, detectedLanguage: String?): String? {
        if (TranslationScriptDetectionPolicy.isHanDominantWithoutKanaOrHangul(text) &&
            detectedLanguage.equals("en", ignoreCase = true)
        ) return null
        return detectedLanguage
    }

    fun resolve(
        text: String,
        scriptLanguage: String?,
        pageLanguageHint: String?,
        lineLanguageGuess: String?,
        sourceLanguageOverride: String? = null
    ): String? {
        sourceLanguageOverride?.takeIf { it.isNotBlank() }?.let { return it }

        // A mixed Kana/Hangul region is not safely attributable to either
        // language, so do not borrow a page hint or line guess for it.
        if (TranslationScriptDetectionPolicy.hasMixedKanaAndHangul(text)) return null

        // Clear script ranges (Kana, Hangul, Han) must win over a misleading
        // statistical guess such as "en" from a short line.
        if (!scriptLanguage.isNullOrBlank()) return scriptLanguage

        // Han glyphs are shared by Chinese and Japanese. If the statistical
        // detector calls a Han-dominant bubble English, do not silently accept
        // that result: keep it unresolved unless another non-English signal
        // identifies the page. This is safer than presenting untranslated
        // CJK dialogue as confidently detected English.
        if (TranslationScriptDetectionPolicy.isHanDominantWithoutKanaOrHangul(text)) {
            return sequenceOf(pageLanguageHint, lineLanguageGuess)
                .filterNotNull()
                .firstOrNull { !it.equals("en", ignoreCase = true) }
        }

        return if (LanguageIdentificationSamplePolicy.shouldUsePageHint(text)) {
            pageLanguageHint ?: lineLanguageGuess
        } else {
            lineLanguageGuess ?: pageLanguageHint
        }
    }
}
