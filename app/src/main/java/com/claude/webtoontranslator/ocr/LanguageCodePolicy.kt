package com.claude.webtoontranslator.ocr

import java.util.Locale

/** Normalizes ML Kit BCP-47 tags for the two-letter source codes used by MyMemory. */
internal object LanguageCodePolicy {
    fun normalizeForOnlineProvider(code: String?): String? {
        if (code.isNullOrBlank() || code.equals("und", ignoreCase = true)) return null
        val normalized = code.lowercase(Locale.ROOT)
            .substringBefore("-")
            .substringBefore("_")
            .trim()
        val mapped = if (normalized == "fil") "tl" else normalized
        return mapped.takeIf { it.length == 2 }
    }
}
