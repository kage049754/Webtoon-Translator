package com.claude.webtoontranslator.ocr

/**
 * Resolves only scripts with distinctive Unicode evidence. Kana identifies
 * Japanese and Hangul identifies Korean. Han-only text is deliberately left
 * ambiguous because Japanese kanji and Chinese Han characters overlap; let
 * confidence-aware language identification resolve it instead of guessing.
 */
internal object TranslationScriptDetectionPolicy {
    fun hasMixedKanaAndHangul(text: String): Boolean {
        var hasKana = false
        var hasHangul = false
        for (character in text) {
            if (character in '\u3040'..'\u30FF') hasKana = true
            if (character in '\uAC00'..'\uD7AF') hasHangul = true
            if (hasKana && hasHangul) return true
        }
        return false
    }

    fun detectLanguageCode(text: String): String? {
        if (hasMixedKanaAndHangul(text)) return null
        var japanese = 0
        var korean = 0

        for (character in text) {
            when {
                character in '\u3040'..'\u30FF' -> japanese++
                character in '\uAC00'..'\uD7AF' -> korean++
            }
        }

        return when {
            japanese > 0 && korean == 0 -> "ja"
            korean > 0 && japanese == 0 -> "ko"
            else -> null
        }
    }

    /** Han-only text is ambiguous, but it must never be confidently relabeled English. */
    fun isHanDominantWithoutKanaOrHangul(text: String): Boolean {
        var han = 0
        var otherLetters = 0
        var kanaOrHangul = false
        for (character in text) {
            when {
                character in '\u4E00'..'\u9FFF' -> han++
                character in '\u3040'..'\u30FF' || character in '\uAC00'..'\uD7AF' -> {
                    kanaOrHangul = true
                    otherLetters++
                }
                character.isLetter() -> otherLetters++
            }
        }
        val total = han + otherLetters
        return han > 0 && !kanaOrHangul && han.toFloat() / total.coerceAtLeast(1) >= 0.7f
    }
}
