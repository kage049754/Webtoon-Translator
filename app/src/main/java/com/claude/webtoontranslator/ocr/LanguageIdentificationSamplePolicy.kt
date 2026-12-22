package com.claude.webtoontranslator.ocr

/**
 * Builds a short in-memory language-identification sample from OCR regions.
 * ML Kit consumes at most 200 characters. Sampling each region fairly prevents
 * one long heading or speech bubble from hiding the language used elsewhere.
 */
internal object LanguageIdentificationSamplePolicy {
    const val MAX_SAMPLE_CHARACTERS = 200
    const val MIN_BLOCK_LETTERS_FOR_INDEPENDENT_ID = 24
    private const val MAX_SAMPLE_BLOCKS = 12

    fun buildSample(texts: Iterable<String>): String {
        val parts = texts.asSequence()
            .map { text ->
                text.replace("\u0000", "")
                    .replace(Regex("[\\t\\r\\n]+"), " ")
                    .replace(Regex("\\s{2,}"), " ")
                    .trim()
            }
            .filter { text -> text.count(Char::isLetter) >= 2 }
            .toList()
        if (parts.isEmpty()) return ""

        val sampledParts = parts.take(MAX_SAMPLE_BLOCKS)
        val separatorBudget = sampledParts.size - 1
        val perBlockBudget = (
            (MAX_SAMPLE_CHARACTERS - separatorBudget) / sampledParts.size
        ).coerceAtLeast(1)

        return sampledParts
            .joinToString(" ") { text -> takeWithoutSplittingSurrogate(text, perBlockBudget) }
            .let { sample -> takeWithoutSplittingSurrogate(sample, MAX_SAMPLE_CHARACTERS) }
            .trim()
    }

    private fun takeWithoutSplittingSurrogate(text: String, maxLength: Int): String {
        if (text.length <= maxLength) return text
        var end = maxLength
        if (
            end > 0 &&
            end < text.length &&
            text[end - 1].isHighSurrogate() &&
            text[end].isLowSurrogate()
        ) {
            end--
        }
        return text.substring(0, end)
    }

    /** Short Latin bubbles inherit the page language; script-specific text never does. */
    fun shouldUsePageHint(text: String): Boolean {
        val letters = text.count(Char::isLetter)
        return letters in 1 until MIN_BLOCK_LETTERS_FOR_INDEPENDENT_ID
    }
}
