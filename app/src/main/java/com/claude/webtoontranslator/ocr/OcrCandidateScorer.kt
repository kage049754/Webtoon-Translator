package com.claude.webtoontranslator.ocr

/** Ranks overlapping OCR candidates using their script and text quality. */
object OcrCandidateScorer {
    fun score(text: String, recognizer: String?, preferred: String? = null): Int {
        val letters = text.count { it.isLetter() }
        if (letters == 0) return 0
        val matching = text.count { c ->
            when (recognizer) {
                "korean" -> c in '\uAC00'..'\uD7AF'
                "japanese" -> c in '\u3040'..'\u30FF' || c in '\u4E00'..'\u9FFF'
                "chinese" -> c in '\u4E00'..'\u9FFF'
                "latin" -> c.isLetter() && c.code < 0x0250
                else -> c.isLetter()
            }
        }
        val ratio = matching.toFloat() / letters
        val symbols = text.count { !it.isLetterOrDigit() && !it.isWhitespace() }
        val preference = if (recognizer != null && recognizer == preferred && ratio >= 0.5f) 12 else 0
        val scriptBonus = if (recognizer in setOf("korean", "japanese", "chinese") && ratio >= 0.75f) 8 else 0
        return (ratio * 100).toInt() + minOf(letters, 20) - minOf(symbols, 10) * 2 + preference + scriptBonus
    }
}
