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

    const val MAX_PAGE_CONTEXT_REGIONS = 6
    const val MIN_REGION_LETTERS_FOR_ID = 4
    const val MAX_REGION_CHARACTERS = 200

    /**
     * Keeps OCR regions independent because ML Kit's confidence distribution
     * describes the language of the entire input string, not multiple languages.
     * Evenly samples page order so a long early bubble cannot hide later dialogue.
     */
    fun buildRegionSamples(texts: Iterable<String>): List<String> {
        val regions = texts.asSequence()
            .map(::normalizeRegion)
            .filter { it.count(Char::isLetter) >= MIN_REGION_LETTERS_FOR_ID }
            .toList()
        if (regions.isEmpty()) return emptyList()

        val selected = if (regions.size <= MAX_PAGE_CONTEXT_REGIONS) {
            regions
        } else {
            (0 until MAX_PAGE_CONTEXT_REGIONS).map { index ->
                val sourceIndex = index * (regions.lastIndex) / (MAX_PAGE_CONTEXT_REGIONS - 1)
                regions[sourceIndex]
            }
        }

        return selected.map { takeWithoutSplittingSurrogate(it, MAX_REGION_CHARACTERS) }
    }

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

    private fun normalizeRegion(text: String): String = text
        .replace("\u0000", "")
        .replace(Regex("[\\t\\r\\n]+"), " ")
        .replace(Regex("\\s{2,}"), " ")
        .trim()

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
