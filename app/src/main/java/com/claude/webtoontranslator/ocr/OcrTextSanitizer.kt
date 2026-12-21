package com.claude.webtoontranslator.ocr

/** Pure text cleanup and OCR-noise filtering, kept separate for JVM unit tests. */
internal object OcrTextSanitizer {
    fun normalize(text: String): String = text
        .replace("\u0000", "")
        .replace(Regex("[\t\r\n]+"), " ")
        .replace(Regex("\\s{2,}"), " ")
        .trim()

    /** Preserve meaningful single CJK glyphs while rejecting common OCR artifacts. */
    fun isPlausibleText(text: String): Boolean {
        val compact = text.filterNot { it.isWhitespace() }
        if (compact.isEmpty()) return false
        val letters = compact.count { it.isLetter() }
        if (letters == 0) return false
        val containsCjk = compact.any { isCjk(it) }
        val containsDevanagari = compact.any { it in '\u0900'..'\u097F' }
        val digits = compact.count { it.isDigit() }
        val symbols = compact.length - letters - digits
        if (symbols.toFloat() / compact.length > 0.45f) return false
        if (digits > (letters * 0.6f).toInt()) return false
        if (!containsCjk && !containsDevanagari && letters < 2 && compact !in setOf("I", "A", "a")) return false
        return true
    }

    fun containsTargetScript(text: String): Boolean = text.any { isCjk(it) || it in '\u0900'..'\u097F' }

    private fun isCjk(character: Char): Boolean =
        character in '\u3040'..'\u30FF' ||
            character in '\uAC00'..'\uD7AF' ||
            character in '\u4E00'..'\u9FFF'
}
