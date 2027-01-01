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
    private val transformedRotatedCodePoints = setOf(
        0x2018, 0x2019, 0x201C, 0x201D,
        0xFF08, 0xFF09, 0xFF1A, 0xFF1B,
        0xFF3B, 0xFF3D, 0xFF3F,
        0xFF5B, 0xFF5C, 0xFF5D, 0xFF5E, 0xFF5F, 0xFF60,
        0xFFE3
    )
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
        return fallbackOrientationForCodePoint(codePoint)
    }

    /**
     * Conservative UAX #50 fallback for Android 7–9, where Android ICU's
     * Vertical_Orientation property is unavailable. Classify known Tu/Tr
     * characters before script-level upright defaults (notably prolonged
     * Katakana sound mark U+30FC).
     */
    internal fun fallbackOrientationForCodePoint(codePoint: Int): VerticalTextOrientation {
        if (
            codePoint == 0x3001 || codePoint == 0x3002 ||
            codePoint == 0xFF01 || codePoint == 0xFF0C ||
            codePoint == 0xFF0E || codePoint == 0xFF1F ||
            codePoint in 0xFE50..0xFE52
        ) {
            return VerticalTextOrientation.TRANSFORMED_UPRIGHT
        }

        if (
            codePoint in 0x3008..0x3011 ||
            codePoint in 0x3014..0x301F ||
            codePoint == 0x3030 ||
            codePoint == 0x30A0 ||
            codePoint == 0x30FC ||
            codePoint in transformedRotatedCodePoints ||
            codePoint in 0xFE59..0xFE5E
        ) {
            return VerticalTextOrientation.TRANSFORMED_ROTATED
        }
        when (Character.UnicodeScript.of(codePoint)) {
            Character.UnicodeScript.HAN,
            Character.UnicodeScript.HIRAGANA,
            Character.UnicodeScript.KATAKANA,
            Character.UnicodeScript.HANGUL,
            Character.UnicodeScript.BOPOMOFO,
            Character.UnicodeScript.YI -> return VerticalTextOrientation.UPRIGHT
            else -> Unit
        }

        // Remaining CJK punctuation/fullwidth forms keep an upright fallback.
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
