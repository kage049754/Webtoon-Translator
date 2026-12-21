package com.claude.webtoontranslator.ocr

/**
 * Identifies scripts that disambiguate Japanese, Korean, and Chinese OCR.
 *
 * Kana is decisive for Japanese even when a page contains more Han characters;
 * Hangul is decisive for Korean. Han-only text remains Chinese/ambiguous because
 * Japanese kanji and Chinese Han glyphs cannot reliably be distinguished by range.
 */
internal object OcrScriptDetectionPolicy {
    fun detect(text: String): String? {
        if (text.any { it in '\u3040'..'\u30FF' }) return "japanese"
        if (text.any { it in '\uAC00'..'\uD7AF' }) return "korean"
        if (text.any { it in '\u0900'..'\u097F' }) return "devanagari"
        if (text.any { it in '\u4E00'..'\u9FFF' }) return "chinese"
        if (text.any { it.isLetter() }) return "latin"
        return null
    }
}
