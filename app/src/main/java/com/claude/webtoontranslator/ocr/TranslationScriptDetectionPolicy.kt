package com.claude.webtoontranslator.ocr

/**
 * Resolves scripts that are distinctive enough to identify without statistical
 * language detection. Latin text deliberately returns null so ML Kit Language ID
 * can distinguish Spanish/French from English instead of treating all Latin text
 * as English.
 */
internal object TranslationScriptDetectionPolicy {
    fun detectLanguageCode(text: String): String? {
        var japanese = 0
        var korean = 0
        var chinese = 0

        for (character in text) {
            when {
                character in '\u3040'..'\u30FF' -> japanese++
                character in '\uAC00'..'\uD7AF' -> korean++
                character in '\u4E00'..'\u9FFF' -> chinese++
            }
        }

        return when {
            japanese > 0 -> "ja"
            korean > 0 -> "ko"
            chinese > 0 -> "zh"
            else -> null
        }
    }
}
