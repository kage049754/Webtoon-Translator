package com.claude.webtoontranslator.service

import android.os.Build
import android.icu.lang.UCharacter
import android.icu.lang.UProperty

/**
 * Uses Android ICU's Unicode Vertical_Orientation property where available.
 * Android 7–9 use a conservative script/range fallback; no network or
 * downloaded character data is required.
 */
internal object VerticalTextOrientationResolver {
    fun groupRuns(clusters: List<String>): List<VerticalTextRun> =
        VerticalTextLayoutPolicy.groupRuns(clusters, ::orientationForCodePoint)

    private fun orientationForCodePoint(codePoint: Int): VerticalTextOrientation {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            return when (
                UCharacter.getIntPropertyValue(codePoint, UProperty.VERTICAL_ORIENTATION)
            ) {
                UCharacter.VerticalOrientation.ROTATED ->
                    VerticalTextOrientation.ROTATED
                UCharacter.VerticalOrientation.TRANSFORMED_ROTATED ->
                    VerticalTextOrientation.TRANSFORMED_ROTATED
                UCharacter.VerticalOrientation.TRANSFORMED_UPRIGHT ->
                    VerticalTextOrientation.TRANSFORMED_UPRIGHT
                else -> VerticalTextOrientation.UPRIGHT
            }
        }
        return fallbackOrientation(codePoint)
    }

    private fun fallbackOrientation(codePoint: Int): VerticalTextOrientation {
        when (Character.UnicodeScript.of(codePoint)) {
            Character.UnicodeScript.HAN,
            Character.UnicodeScript.HIRAGANA,
            Character.UnicodeScript.KATAKANA,
            Character.UnicodeScript.HANGUL,
            Character.UnicodeScript.BOPOMOFO,
            Character.UnicodeScript.YI -> return VerticalTextOrientation.UPRIGHT
            else -> Unit
        }

        // Common CJK punctuation and fullwidth forms use upright fallback glyphs.
        if (
            codePoint in 0x3000..0x303F ||
            codePoint in 0xFE10..0xFE1F ||
            codePoint in 0xFE30..0xFE4F ||
            codePoint in 0xFF01..0xFF60 ||
            codePoint in 0xFFE0..0xFFE6 ||
            codePoint in 0x1F000..0x1FAFF ||
            codePoint in 0x2600..0x27BF
        ) {
            return VerticalTextOrientation.UPRIGHT
        }
        return VerticalTextOrientation.ROTATED
    }
}
