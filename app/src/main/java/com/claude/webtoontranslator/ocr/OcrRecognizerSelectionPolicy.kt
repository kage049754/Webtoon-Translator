package com.claude.webtoontranslator.ocr

/**
 * Keeps fast mode responsive without permanently locking OCR to the previous page's script.
 * Japanese and Korean have distinctive kana/Hangul characters, and Devanagari has its own
 * recognizer. Fast mode falls back when another distinctive script appears in the same scan.
 * Chinese shares Han characters with Japanese, so it deliberately keeps full recognizer coverage.
 */
internal object OcrRecognizerSelectionPolicy {
    private val fastScripts = setOf("japanese", "korean", "devanagari")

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
        val hasDevanagari = recognizedText.any { it in '\u0900'..'\u097F' }
        val hasHan = recognizedText.any { it in '\u4E00'..'\u9FFF' }

        return when (preferred) {
            "japanese" -> !hasJapanese || hasKorean || hasDevanagari
            "korean" -> !hasKorean || hasJapanese || hasDevanagari
            "devanagari" -> !hasDevanagari || hasJapanese || hasKorean || hasHan
            else -> false
        }
    }
}
