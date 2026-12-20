package com.claude.webtoontranslator.ocr

/**
 * Keeps fast mode responsive without permanently locking OCR to the previous page's script.
 * When the preferred CJK script is recognizable, use it with Latin OCR first; if the detected
 * script changes, is mixed with another CJK script, or cannot be identified, run the remaining
 * recognizers as a safe fallback.
 */
internal object OcrRecognizerSelectionPolicy {
    private val fastScripts = setOf("japanese", "korean", "chinese")

    fun selectRecognizerNames(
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
        val hasChinese = recognizedText.any { it in '\u4E00'..'\u9FFF' }

        return when (preferred) {
            "japanese" -> !hasJapanese || hasKorean
            "korean" -> !hasKorean || hasJapanese
            "chinese" -> !hasChinese || hasJapanese || hasKorean
            else -> false
        }
    }
}
