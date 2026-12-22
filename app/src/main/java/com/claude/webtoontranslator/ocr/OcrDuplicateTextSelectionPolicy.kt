package com.claude.webtoontranslator.ocr

import kotlin.math.abs

/** Deterministic text choice when multiple recognizers report the same OCR region. */
internal object OcrDuplicateTextSelectionPolicy {
    data class Candidate(
        val text: String,
        val confidence: Float
    )

    fun choose(first: Candidate, second: Candidate): String {
        val firstCompact = OcrTextSanitizer.compactWhitespace(first.text)
        val secondCompact = OcrTextSanitizer.compactWhitespace(second.text)
        val firstHasTargetScript = OcrTextSanitizer.containsTargetScript(firstCompact)
        val secondHasTargetScript = OcrTextSanitizer.containsTargetScript(secondCompact)

        if (firstHasTargetScript != secondHasTargetScript) {
            return if (firstHasTargetScript) first.text else second.text
        }

        if (
            first.confidence > 0f &&
            second.confidence > 0f &&
            abs(first.confidence - second.confidence) >= 0.06f
        ) {
            return if (first.confidence >= second.confidence) first.text else second.text
        }

        return when {
            secondCompact.length > firstCompact.length -> second.text
            firstCompact.length > secondCompact.length -> first.text
            else -> first.text
        }
    }
}
