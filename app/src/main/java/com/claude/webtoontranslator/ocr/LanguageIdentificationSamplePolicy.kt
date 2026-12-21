package com.claude.webtoontranslator.ocr

/**
 * Builds a short in-memory language-identification sample from all OCR regions.
 * ML Kit consumes at most 200 characters; combining speech bubbles gives short
 * dialogue the context that individual one-word snippets do not contain.
 */
internal object LanguageIdentificationSamplePolicy {
    const val MAX_SAMPLE_CHARACTERS = 200
    const val MIN_BLOCK_LETTERS_FOR_INDEPENDENT_ID = 24

    fun buildSample(texts: Iterable<String>): String {
        val parts = texts.asSequence()
            .map { text ->
                text.replace("\\u0000", "")
                    .replace(Regex("[\\t\\r\\n]+"), " ")
                    .replace(Regex("\\s{2,}"), " ")
                    .trim()
            }
            .filter { text -> text.count(Char::isLetter) >= 2 }
            .toList()
        if (parts.isEmpty()) return ""
        return parts.joinToString(" ").take(MAX_SAMPLE_CHARACTERS).trim()
    }

    /** Short Latin bubbles inherit the page language; script-specific text never does. */
    fun shouldUsePageHint(text: String): Boolean {
        val letters = text.count(Char::isLetter)
        return letters in 1 until MIN_BLOCK_LETTERS_FOR_INDEPENDENT_ID
    }
}
