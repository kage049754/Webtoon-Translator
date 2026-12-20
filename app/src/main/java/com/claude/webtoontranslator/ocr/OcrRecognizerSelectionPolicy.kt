package com.claude.webtoontranslator.ocr

/**
 * Keeps fast mode responsive without permanently locking OCR to the previous page's script.
 * When the preferred CJK script is recognizable, use it with Latin OCR first; if the detected
 * script changes or cannot be identified, run the remaining recognizers as a safe fallback.
 */
internal object OcrRecognizerSelectionPolicy {
    private val fastScripts = setOf("japanese", "korean", "chinese")

    fun selectRecognizerNames(
        performanceMode: String,
        preferredScript: String?,
        availableNames: List<String>
    ): List<String> {
        if (performanceMode != "fast" || preferredScript !in fastScripts) {
            return availableNames
        }

        return listOf(preferredScript, "latin").filter { it in availableNames }
    }

    fun shouldFallback(
        performanceMode: String,
        preferredScript: String?,
        recognizedText: String
    ): Boolean {
        if (performanceMode != "fast" || preferredScript !in fastScripts) return false
        return detectScript(recognizedText) != preferredScript
    }

    private fun detectScript(text: String): String? = when {
        text.any { it in '\u3040'..'\u30FF' } -> "japanese"
        text.any { it in '\uAC00'..'\uD7AF' } -> "korean"
        text.any { it in '\u4E00'..'\u9FFF' } -> "chinese"
        text.any { it.isLetter() && it.code < 0x0250 } -> "latin"
        else -> null
    }
}
