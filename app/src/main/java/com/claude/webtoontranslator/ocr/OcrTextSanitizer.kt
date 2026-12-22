package com.claude.webtoontranslator.ocr

/** Pure text cleanup and OCR-noise filtering, kept separate for JVM unit tests. */
internal object OcrTextSanitizer {
    private val lineBreakRegex = Regex("[\\t\\r\\n]+")
    private val repeatedWhitespaceRegex = Regex("\\\\s{2,}")
    private val allWhitespaceRegex = Regex("\\\\s")

    fun normalize(text: String): String = text
        .replace("\u0000", "")
        .replace(lineBreakRegex, " ")
        .replace(repeatedWhitespaceRegex, " ")
        .trim()

    /** Removes whitespace using a precompiled pattern on hot OCR selection paths. */
    fun compactWhitespace(text: String): String = text.replace(allWhitespaceRegex, "")

    /** Preserve meaningful single CJK glyphs while rejecting common OCR artifacts. */
    fun isPlausibleText(text: String): Boolean {
        val compact = text.filterNot { it.isWhitespace() }
        if (compact.isEmpty()) return false
        val letters = compact.count { it.isLetter() }
        if (letters == 0) return false
        val containsCjk = compact.any { isCjk(it) }
        val containsDevanagari = compact.any { it in '\u0900'..'\u097F' }
        val digits = compact.count { it.isDigit() }
        // Vowel signs, virama, and other combining marks are meaningful parts
        // of Indic graphemes, not punctuation/noise. Exclude them from the
        // symbol ratio while still requiring at least one actual letter.
        val lettersAndMarks = compact.count { it.isLetter() || it.isCombiningMark() }
        val symbols = compact.length - lettersAndMarks - digits
        if (symbols.toFloat() / compact.length > 0.45f) return false
        if (digits > (letters * 0.6f).toInt()) return false
        if (!containsCjk && !containsDevanagari && letters < 2 && compact !in setOf("I", "A", "a")) return false
        return true
    }

    fun containsTargetScript(text: String): Boolean = text.any { isCjk(it) || it in '\u0900'..'\u097F' }

    private fun Char.isCombiningMark(): Boolean = when (Character.getType(this)) {
        Character.NON_SPACING_MARK.toInt(),
        Character.COMBINING_SPACING_MARK.toInt(),
        Character.ENCLOSING_MARK.toInt() -> true
        else -> false
    }

    private fun isCjk(character: Char): Boolean =
        character in '\u3040'..'\u30FF' ||
            character in '\uAC00'..'\uD7AF' ||
            character in '\u4E00'..'\u9FFF'
}
