package com.claude.webtoontranslator.ocr

/** Joins OCR lines without inserting artificial word spaces into CJK text. */
object OcrLineTextJoinPolicy {
    fun join(parts: List<String>, recognizerScript: String?): String {
        val separator = if (recognizerScript == "japanese" || recognizerScript == "chinese") "" else " "
        return parts.joinToString(separator)
            .replace(Regex("\\s{2,}"), " ")
            .trim()
    }
}
