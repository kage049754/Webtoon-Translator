package com.claude.webtoontranslator.service

/**
 * Unicode-safe tokenization for the floating translation overlay.
 *
 * Kotlin Char iteration walks UTF-16 code units, not Unicode code points. That
 * can split supplementary CJK ideographs and emoji into invalid surrogate
 * halves. Keep each code point intact when wrapping CJK text or breaking a
 * single overlong word.
 */
internal object OverlayTextTokenPolicy {
    fun containsCjk(text: String): Boolean =
        forEachCodePoint(text) { codePoint ->
            when (Character.UnicodeScript.of(codePoint)) {
                Character.UnicodeScript.HAN,
                Character.UnicodeScript.HIRAGANA,
                Character.UnicodeScript.KATAKANA,
                Character.UnicodeScript.HANGUL -> true
                else -> false
            }
        }

    fun tokens(text: String): List<String> =
        if (containsCjk(text)) {
            splitCodePoints(text).map { token ->
                if (token.all(Char::isWhitespace)) " " else token
            }
        } else {
            text.split(" ")
        }

    fun splitCodePoints(text: String): List<String> {
        if (text.isEmpty()) return emptyList()
        val result = mutableListOf<String>()
        var offset = 0
        while (offset < text.length) {
            val codePoint = text.codePointAt(offset)
            val nextOffset = offset + Character.charCount(codePoint)
            result += text.substring(offset, nextOffset)
            offset = nextOffset
        }
        return result
    }

    private inline fun forEachCodePoint(
        text: String,
        predicate: (Int) -> Boolean
    ): Boolean {
        var offset = 0
        while (offset < text.length) {
            val codePoint = text.codePointAt(offset)
            if (predicate(codePoint)) return true
            offset += Character.charCount(codePoint)
        }
        return false
    }
}
