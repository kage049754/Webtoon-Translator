package com.claude.webtoontranslator.ocr

/**
 * Resolves only scripts with distinctive Unicode evidence. Kana identifies
 * Japanese and Hangul identifies Korean. Han-only text is deliberately left
 * ambiguous because Japanese kanji and Chinese Han characters overlap; let
 * confidence-aware language identification resolve it instead of guessing.
 */
internal object TranslationScriptDetectionPolicy {
    fun detectLanguageCode(text: String): String? {
        var japanese = 0
        var korean = 0

        for (character in text) {
            when {
                character in '\u3040'..'\u30FF' -> japanese++
                character in '\uAC00'..'\uD7AF' -> korean++
            }
        }

        return when {
            japanese > 0 -> "ja"
            korean > 0 -> "ko"
            else -> null
        }
    }
}
