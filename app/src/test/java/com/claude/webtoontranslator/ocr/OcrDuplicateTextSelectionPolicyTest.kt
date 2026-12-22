package com.claude.webtoontranslator.ocr

import org.junit.Assert.assertEquals
import org.junit.Test

class OcrDuplicateTextSelectionPolicyTest {
    @Test fun targetScriptWinsOverLatinEvenWhenLatinConfidenceIsHigher() {
        val latin = OcrDuplicateTextSelectionPolicy.Candidate("Hello", 0.99f)

        listOf("こんにちは", "안녕하세요", "你好", "नमस्ते").forEach { scriptText ->
            assertEquals(
                scriptText,
                OcrDuplicateTextSelectionPolicy.choose(
                    first = latin,
                    second = OcrDuplicateTextSelectionPolicy.Candidate(scriptText, 0.10f)
                )
            )
        }
    }

    @Test fun higherConfidenceWinsWhenCandidatesHaveSameScriptAndClearMargin() {
        val result = OcrDuplicateTextSelectionPolicy.choose(
            first = OcrDuplicateTextSelectionPolicy.Candidate("Bonjour", 0.70f),
            second = OcrDuplicateTextSelectionPolicy.Candidate("Hola, ¿qué tal?", 0.80f)
        )

        assertEquals("Hola, ¿qué tal?", result)
    }

    @Test fun longerCompactTextWinsWhenConfidenceMarginIsBelowThreshold() {
        val result = OcrDuplicateTextSelectionPolicy.choose(
            first = OcrDuplicateTextSelectionPolicy.Candidate("Salut", 0.70f),
            second = OcrDuplicateTextSelectionPolicy.Candidate("Bonjour à tous", 0.75f)
        )

        assertEquals("Bonjour à tous", result)
    }

    @Test fun missingConfidenceFallsBackToInformationRichText() {
        val result = OcrDuplicateTextSelectionPolicy.choose(
            first = OcrDuplicateTextSelectionPolicy.Candidate("Hi", 0f),
            second = OcrDuplicateTextSelectionPolicy.Candidate("Hello there", 0.95f)
        )

        assertEquals("Hello there", result)
    }

    @Test fun equalCompactLengthsKeepFirstCandidateAndPreserveOriginalSpacing() {
        val first = "Hello world"
        val result = OcrDuplicateTextSelectionPolicy.choose(
            first = OcrDuplicateTextSelectionPolicy.Candidate(first, 0.72f),
            second = OcrDuplicateTextSelectionPolicy.Candidate("Good night!", 0.73f)
        )

        assertEquals(first, result)
    }

    @Test fun confidenceDifferenceAtThresholdUsesHigherCandidate() {
        val result = OcrDuplicateTextSelectionPolicy.choose(
            first = OcrDuplicateTextSelectionPolicy.Candidate("This longer text is uncertain", 0.74f),
            second = OcrDuplicateTextSelectionPolicy.Candidate("Hi", 0.80f)
        )

        assertEquals("Hi", result)
    }

    @Test fun clearConfidenceDifferenceUsesHigherCandidateEvenWhenItIsShorter() {
        val result = OcrDuplicateTextSelectionPolicy.choose(
            first = OcrDuplicateTextSelectionPolicy.Candidate("This is a longer but uncertain recognition", 0.62f),
            second = OcrDuplicateTextSelectionPolicy.Candidate("Accurate", 0.90f)
        )

        assertEquals("Accurate", result)
    }
}
