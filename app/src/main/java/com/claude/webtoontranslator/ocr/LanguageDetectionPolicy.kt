package com.claude.webtoontranslator.ocr

/**
 * Resolves OCR source language without allowing a weak Latin prediction to
 * override strong kana or Hangul evidence. Han-only text stays ambiguous:
 * accept ML Kit's Chinese/Japanese result, but do not silently label it English.
 */
object LanguageDetectionPolicy {
    fun resolve(
        sourceHint: String,
        identifiedLanguage: String?,
        scriptHint: String?
    ): String? {
        if (!sourceHint.equals("auto", ignoreCase = true)) {
            return normalize(sourceHint)
        }

        val identified = normalize(identifiedLanguage)
        return when (normalize(scriptHint)) {
            "ja", "ko" -> normalize(scriptHint)
            "zh" -> identified?.takeIf { it == "zh" || it == "ja" }
            else -> identified
        }
    }

    private fun normalize(code: String?): String? {
        if (code.isNullOrBlank() || code.equals("und", ignoreCase = true)) return null
        return code.lowercase()
            .substringBefore("-")
            .substringBefore("_")
            .trim()
            .takeIf { it.length == 2 }
    }
}
