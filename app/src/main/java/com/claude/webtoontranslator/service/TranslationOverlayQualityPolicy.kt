package com.claude.webtoontranslator.service

import java.util.Locale

/** Rejects empty, unchanged, corrupted, or implausibly expanded translation results. */
internal object TranslationOverlayQualityPolicy {
    fun isUsable(sourceText: String, translatedText: String?): Boolean {
        val source = sourceText.trim()
        val translated = translatedText?.trim().orEmpty()
        if (source.isBlank() || translated.isBlank()) return false

        val sourceLetters = source.count { it.isLetter() }
        val translatedLetters = translated.count { it.isLetter() }
        if (sourceLetters == 0 || translatedLetters == 0) return false

        val normalizedSource = source.lowercase(Locale.ROOT).replace(Regex("\\s+"), " ")
        val normalizedTranslation = translated.lowercase(Locale.ROOT).replace(Regex("\\s+"), " ")
        if (normalizedSource == normalizedTranslation && source.length >= 2) return false

        // Combining marks are part of many scripts' graphemes (for example
        // Devanagari vowel signs and virama), not punctuation or OCR noise.
        val symbolCount = translated.count {
            !it.isLetterOrDigit() && !it.isWhitespace() && !it.isCombiningMark()
        }
        val symbolRatio = symbolCount.toFloat() / translated.length.coerceAtLeast(1)
        if (symbolRatio > 0.55f) return false

        val maxReasonableLength = (source.length * 8 + 40).coerceAtLeast(80)
        if (translated.length > maxReasonableLength) return false
        return true
    }

    private fun Char.isCombiningMark(): Boolean = when (Character.getType(this)) {
        Character.NON_SPACING_MARK.toInt(),
        Character.COMBINING_SPACING_MARK.toInt(),
        Character.ENCLOSING_MARK.toInt() -> true
        else -> false
    }
}
