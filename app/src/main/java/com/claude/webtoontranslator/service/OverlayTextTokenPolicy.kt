package com.claude.webtoontranslator.service

import android.icu.text.BreakIterator
import java.util.Locale

/**
 * Unicode-safe tokenization for the floating translation overlay.
 *
 * Script detection works on Unicode code points. Visual wrapping uses ICU
 * grapheme-cluster boundaries so combining marks, emoji modifiers, variation
 * selectors, flags, and zero-width-joiner sequences remain intact.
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
            splitGraphemeClusters(text).map { token ->
                if (token.all(Char::isWhitespace)) " " else token
            }
        } else {
            text.split(" ")
        }

    /**
     * Splits text at logical-character boundaries (Unicode UAX #29).
     *
     * Android ICU is available from the app's minimum API level (24). It keeps
     * multi-code-point graphemes together instead of splitting them into
     * surrogate halves or detached combining/emoji sequence components.
     */
    fun splitGraphemeClusters(text: String): List<String> {
        if (text.isEmpty()) return emptyList()

        val iterator = BreakIterator.getCharacterInstance(Locale.ROOT)
        iterator.setText(text)

        val clusters = mutableListOf<String>()
        var start = iterator.first()
        var end = iterator.next()
        while (end != BreakIterator.DONE) {
            clusters += text.substring(start, end)
            start = end
            end = iterator.next()
        }
        return clusters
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
