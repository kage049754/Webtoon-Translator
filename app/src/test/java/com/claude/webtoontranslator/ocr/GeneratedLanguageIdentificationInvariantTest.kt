package com.claude.webtoontranslator.ocr

import java.util.Locale
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Test

/**
 * Deterministic generated checks for language-ID ambiguity and cancellation.
 *
 * These properties protect the translator from silently converting mixed or
 * weak language evidence into a confident page hint, and from treating caller
 * cancellation as an ordinary model/provider failure.
 */
class GeneratedLanguageIdentificationInvariantTest {

    @Test
    fun generatedConfidenceCandidatesAreOrderIndependentAndRespectThresholds() {
        val random = Random(0x1A6E)
        val tags = listOf("en", "es", "fr", "fil", "hi", "ja", "ko", "zh", "und", "", " ")
        val invalidScores = listOf(Float.NaN, Float.POSITIVE_INFINITY, Float.NEGATIVE_INFINITY, -0.1f, 1.1f)

        repeat(1_000) { sample ->
            val candidates = List(random.nextInt(0, 18)) {
                val score = when (random.nextInt(0, 8)) {
                    0 -> invalidScores[random.nextInt(invalidScores.size)]
                    else -> random.nextInt(0, 1_001) / 1_000f
                }
                LanguageIdentificationConfidencePolicy.Candidate(
                    languageTag = tags[random.nextInt(tags.size)],
                    confidence = score
                )
            }
            val minimum = random.nextInt(100, 901) / 1_000f
            val margin = random.nextInt(1, 501) / 1_000f

            val valid = candidates.filter { candidate ->
                candidate.languageTag.isNotBlank() &&
                    !candidate.languageTag.equals("und", ignoreCase = true) &&
                    candidate.confidence.isFinite() &&
                    candidate.confidence in 0f..1f
            }.sortedByDescending { it.confidence }
            val expected = valid.firstOrNull()?.let { best ->
                val second = valid.getOrNull(1)
                if (
                    best.confidence >= minimum &&
                    (second == null || best.confidence - second.confidence >= margin)
                ) best.languageTag else null
            }

            assertEquals(
                "sample=$sample oracle selection",
                expected,
                LanguageIdentificationConfidencePolicy.select(candidates, minimum, margin)
            )
            assertEquals(
                "sample=$sample shuffled selection",
                expected,
                LanguageIdentificationConfidencePolicy.select(candidates.shuffled(random), minimum, margin)
            )
        }
    }

    @Test
    fun generatedPageConsensusMatchesUnanimityAndEvidenceRequirements() {
        val random = Random(0xC05E)
        val tags = listOf("es", "ES", " fr ", "hi", "fil", "tl", "ja", "ko", "zh", "", " ")

        repeat(1_000) { sample ->
            val candidates = List(random.nextInt(0, 16)) {
                LanguageIdentificationPageConsensusPolicy.Candidate(
                    languageCode = tags[random.nextInt(tags.size)],
                    letterCount = random.nextInt(-2, 36)
                )
            }
            val eligible = candidates.filter {
                it.languageCode.isNotBlank() &&
                    it.letterCount >= LanguageIdentificationSamplePolicy.MIN_REGION_LETTERS_FOR_ID
            }
            val normalizedLanguages = eligible.map {
                it.languageCode.trim().lowercase(Locale.ROOT)
            }.distinct()
            val expected = if (
                eligible.size >= LanguageIdentificationPageConsensusPolicy.MIN_CONFIDENT_REGIONS &&
                eligible.sumOf { it.letterCount } >= LanguageIdentificationPageConsensusPolicy.MIN_TOTAL_LETTERS
            ) normalizedLanguages.singleOrNull() else null

            assertEquals(
                "sample=$sample oracle consensus",
                expected,
                LanguageIdentificationPageConsensusPolicy.select(candidates)
            )
            assertEquals(
                "sample=$sample permutation invariance",
                expected,
                LanguageIdentificationPageConsensusPolicy.select(candidates.shuffled(random))
            )
        }
    }

    @Test
    fun generatedConfidentDisagreementNeverUsesTheMajorityLanguage() {
        val random = Random(0xD15A)
        val languages = listOf("es", "fr", "hi", "fil", "ja", "ko", "zh")

        repeat(500) { sample ->
            val majority = languages[random.nextInt(languages.size)]
            val minority = languages.first { it != majority }
            val votes = buildList {
                repeat(random.nextInt(2, 9)) {
                    add(
                        LanguageIdentificationPageConsensusPolicy.Candidate(
                            majority,
                            random.nextInt(4, 25)
                        )
                    )
                }
                add(
                    LanguageIdentificationPageConsensusPolicy.Candidate(
                        minority,
                        random.nextInt(4, 25)
                    )
                )
            }.shuffled(random)

            assertNull(
                "sample=$sample minority disagreement must suppress the page hint",
                LanguageIdentificationPageConsensusPolicy.select(votes)
            )
        }
    }

    @Test
    fun generatedScriptEvidenceUsesTheDocumentedPrecedenceAndKeepsHanAmbiguous() {
        val random = Random(0x5C71)
        val scripts = listOf(
            '\u3042', '\u30AB', // Kana
            '\uAC00', '\uD55C', // Hangul
            '\u0928', '\u092E', // Devanagari
            '\u4E2D', '\u6587', // Han
            'A', 'z'
        )
        val expectedByIndex = listOf(
            "japanese", "japanese", "korean", "korean",
            "devanagari", "devanagari", "chinese", "chinese", "latin", "latin"
        )

        repeat(1_000) { sample ->
            val selected = scripts.indices.filter { random.nextBoolean() }
            val text = buildString {
                repeat(random.nextInt(0, 12)) { append("!? 123 ") }
                selected.forEach { append(scripts[it]) }
            }
            val expected = when {
                selected.any { it in 0..1 } -> "japanese"
                selected.any { it in 2..3 } -> "korean"
                selected.any { it in 4..5 } -> "devanagari"
                selected.any { it in 6..7 } -> "chinese"
                selected.any { it in 8..9 } -> "latin"
                else -> null
            }
            assertEquals("sample=$sample", expected, OcrScriptDetectionPolicy.detect(text))
        }

        assertEquals("chinese", OcrScriptDetectionPolicy.detect("中文漢字"))
        assertNull(OcrScriptDetectionPolicy.detect("!? 123 ..."))
        assertEquals(
            "japanese",
            OcrScriptDetectionPolicy.detect("中文漢字かなカナ한글")
        )
        assertEquals(
            "korean",
            OcrScriptDetectionPolicy.detect("中文漢字한글")
        )
    }

    @Test
    fun generatedCancellationExceptionsAreNeverConvertedToFallbackValues() {
        repeat(250) { sample ->
            val cancellation = CancellationException("generated-cancel-$sample")
            var propagated: CancellationException? = null

            try {
                runBlocking {
                    preserveCancellationOrDefault(defaultValue = "fallback") {
                        throw cancellation
                    }
                }
            } catch (caught: CancellationException) {
                propagated = caught
            }

            assertSame("sample=$sample exact cancellation must propagate", cancellation, propagated)
        }
    }

    @Test
    fun generatedOrdinaryFailuresStillUseTheConfiguredFallback() {
        repeat(250) { sample ->
            val fallback = "fallback-$sample"
            val actual = runBlocking {
                preserveCancellationOrDefault(defaultValue = fallback) {
                    throw IllegalStateException("ordinary-failure-$sample")
                }
            }
            assertEquals("sample=$sample", fallback, actual)
        }
    }
}
