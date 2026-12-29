package com.claude.webtoontranslator.util

/** Script hints for short OCR snippets. Han alone can also occur in Japanese. */
object ScriptLanguageHint {
    fun detect(text: String): String? {
        if (text.any { it in '\u3040'..'\u30FF' }) return "ja"
        if (text.any { it in '\uAC00'..'\uD7AF' }) return "ko"
        if (text.any { it in '\u4E00'..'\u9FFF' }) return "zh"
        return null
    }
}
