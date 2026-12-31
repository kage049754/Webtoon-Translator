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

    /**
     * Uses locale-sensitive ICU line-break opportunities for CJK text. If a
     * line-break unit is too wide, the renderer falls back to grapheme-safe
     * splitting and applies [KinsokuLineBreakPolicy] before emitting a line.
     */
    fun tokens(text: String): List<String> =
        if (containsCjk(text)) {
            splitGraphemeClusters(text).map { token ->
                if (token.all(Char::isWhitespace)) " " else token
            }
        } else {
            text.split(" ")
        }

    /** Locale-sensitive wrapping opportunities; [tokens] remains grapheme-based. */
    fun lineBreakTokens(text: String): List<String> =
        if (containsCjk(text)) {
            splitAtLineBreakBoundaries(text, lineBreakLocale(text))
        } else {
            tokens(text)
        }

    /** Locale tag for Compose/Android paragraph engines to use the target script's CJK rules. */
    fun lineBreakLanguageTag(text: String): String? =
        if (containsCjk(text)) lineBreakLocale(text).toLanguageTag() else null

    private fun lineBreakLocale(text: String): Locale = when {
        containsScript(text, setOf(
            Character.UnicodeScript.HIRAGANA,
            Character.UnicodeScript.KATAKANA
        )) -> Locale.JAPAN
        containsScript(text, setOf(Character.UnicodeScript.HANGUL)) -> Locale.KOREA
        containsScript(text, setOf(Character.UnicodeScript.HAN)) -> Locale.CHINA
        else -> Locale.ROOT
    }

    private fun containsScript(
        text: String,
        scripts: Set<Character.UnicodeScript>
    ): Boolean = forEachCodePoint(text) { Character.UnicodeScript.of(it) in scripts }

    private fun splitAtLineBreakBoundaries(text: String, locale: Locale): List<String> {
        if (text.isEmpty()) return emptyList()
        val iterator = BreakIterator.getLineInstance(locale)
        iterator.setText(text)
        val units = mutableListOf<String>()
        var start = iterator.first()
        var end = iterator.next()
        while (end != BreakIterator.DONE) {
            units += text.substring(start, end)
            start = end
            end = iterator.next()
        }
        return mergeUnsafeLineBreakUnits(units)
    }

    /**
     * ICU may expose a locale's normal line-break set, while comic bubbles use
     * a stricter Japanese kinsoku policy. Merge any adjacent units whose join
     * would leave a prohibited character at the start/end of a rendered line.
     */
    private fun mergeUnsafeLineBreakUnits(units: List<String>): List<String> {
        if (units.size < 2) return units
        val merged = mutableListOf<String>()
        units.forEach { unit ->
            val previous = merged.lastOrNull()
            if (previous == null) {
                merged += unit
            } else {
                val previousCluster = splitGraphemeClusters(previous).lastOrNull().orEmpty()
                val nextCluster = splitGraphemeClusters(unit).firstOrNull().orEmpty()
                if (KinsokuLineBreakPolicy.canBreakBetween(previousCluster, nextCluster)) {
                    merged += unit
                } else {
                    merged[merged.lastIndex] = previous + unit
                }
            }
        }
        return merged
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
