package com.claude.webtoontranslator.ocr

import java.util.Locale

/** Normalizes Language ID output to an installed OCR + translation model code. */
internal object OfflineTranslationLanguagePolicy {
    fun normalizeSourceCode(
        detectedCode: String?,
        supportedSourceCodes: Set<String>,
        targetLanguageCode: String = "en"
    ): String? {
        if (detectedCode.isNullOrBlank()) return null

        val normalized = detectedCode
            .trim()
            .lowercase(Locale.ROOT)
            .substringBefore('-')
            .substringBefore('_')
        val candidate = when (normalized) {
            // ML Kit OCR lists Filipino as fil/tl; TranslateLanguage uses tl.
            "fil" -> "tl"
            else -> normalized
        }

        return candidate.takeIf {
            it.isNotBlank() &&
                it != targetLanguageCode.lowercase(Locale.ROOT) &&
                it in supportedSourceCodes
        }
    }
}
