package com.claude.webtoontranslator.ocr

import java.util.Locale

/** Normalizes persisted OCR coverage settings and chooses the low-resource default. */
internal object PerformanceModePolicy {
    fun resolve(savedValue: String?): String =
        when (savedValue?.lowercase(Locale.ROOT)) {
            null -> "fast"
            "fast" -> "fast"
            else -> "full"
        }
}
