package com.claude.webtoontranslator.ocr

/**
 * Keeps fast mode responsive without permanently locking OCR to the previous page's script.
 * Japanese and Korean have distinctive kana/Hangul characters that support a safe fast path.
 * Devanagari keeps full coverage until mixed-script detection can identify unseen scripts before
 * OCR; a Devanagari-only first pass could otherwise miss CJK or Korean text on the same page.
 * Chinese shares Han characters with Japanese, so it also keeps full recognizer coverage.
 */
internal object OcrRecognizerSelectionPolicy {
    private val fastScripts = setOf("japanese", "korean")

    fun selectRecognizerNames(
        performanceMode: String,
        preferredScript: String?,
        availableNames: List<String>
    ): List<String> {
        val preferred = preferredScript ?: return availableNames
        if (performanceMode != "fast" || preferred !in fastScripts) return availableNames
        return listOf(preferred, "latin").filter { it in availableNames }
    }

    /**
     * Fast mode keeps only the prior script and Latin client alive when the
     * script is distinctive. Chinese and unknown/Latin-only pages retain full
     * coverage because safely discarding another recognizer would risk misses.
     */
    fun recognizersToKeep(
        performanceMode: String,
        preferredScript: String?,
        availableNames: List<String>
    ): List<String> {
        val preferred = preferredScript ?: return availableNames
        if (performanceMode != "fast" || preferred !in fastScripts) return availableNames
        return listOf(preferred, "latin").filter { it in availableNames }
    }

    fun shouldFallback(
        performanceMode: String,
        preferredScript: String?,
        recognizedText: String
    ): Boolean {
        val preferred = preferredScript ?: return false
        if (performanceMode != "fast" || preferred !in fastScripts) return false

        val hasJapanese = recognizedText.any { it in '\u3040'..'\u30FF' }
        val hasKorean = recognizedText.any { it in '\uAC00'..'\uD7AF' }
        return when (preferred) {
            "japanese" -> !hasJapanese || hasKorean
            "korean" -> !hasKorean || hasJapanese
            else -> false
        }
    }
}
