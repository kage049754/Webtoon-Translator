package com.claude.webtoontranslator.ocr

/**
 * Keeps fast-mode OCR from becoming permanently Latin-only after one English
 * frame. Automatic mode keeps a rotating second CJK recognizer in the mix;
 * explicit language selection can use its matching recognizer plus Latin.
 */
object OcrRecognizerSelectionPolicy {
    private val allScripts = linkedSetOf("latin", "korean", "japanese", "chinese")
    private val cjkScripts = listOf("japanese", "korean", "chinese")

    fun select(
        performanceMode: String,
        sourceHint: String,
        preferredScript: String?,
        scanCount: Int
    ): Set<String> {
        if (!performanceMode.equals("fast", ignoreCase = true) || scanCount % 4 == 0) {
            return allScripts
        }

        val explicit = !sourceHint.equals("auto", ignoreCase = true)
        val preferred = if (explicit) {
            when (sourceHint.lowercase().substringBefore("-")) {
                "ja" -> "japanese"
                "ko" -> "korean"
                "zh" -> "chinese"
                "en", "es", "fr", "pt", "de", "it" -> "latin"
                else -> preferredScript
            }
        } else {
            preferredScript
        } ?: return allScripts

        if (!explicit && preferred == "latin") return allScripts
        if (preferred == "latin") return setOf("latin")
        if (preferred !in allScripts) return allScripts
        if (explicit) return linkedSetOf(preferred, "latin")

        val fallbacks = cjkScripts.filterNot { it == preferred }
        val rotatingFallback = fallbacks[(scanCount - 1) % fallbacks.size]
        return linkedSetOf(preferred, "latin", rotatingFallback)
    }
}
