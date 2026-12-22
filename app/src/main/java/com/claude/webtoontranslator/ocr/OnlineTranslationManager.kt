package com.claude.webtoontranslator.ocr

import com.google.mlkit.nl.languageid.LanguageIdentification
import com.claude.webtoontranslator.util.LazyInFlightResource
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import org.json.JSONObject
import java.net.URL
import java.net.URLEncoder
import java.nio.charset.StandardCharsets

class OnlineTranslationManager {

    companion object {
        private const val ENDPOINT =
            "https://api.mymemory.translated.net/get"

        private const val TIMEOUT_MS = 12_000

        // MyMemory documents a 500-byte limit for the q parameter.
        // Keep a safety margin.
        private const val MAX_QUERY_BYTES = 450
        private const val MAX_RESPONSE_BYTES = 32 * 1024
        private const val MAX_CONCURRENT_REQUESTS = 3

        val SUPPORTED_TARGET_LANGUAGES: List<Pair<String, String>> =
            listOf(
                "en" to "English",
                "fr" to "French",
                "es" to "Spanish",
                "de" to "German",
                "pt" to "Portuguese",
                "it" to "Italian",
                "ru" to "Russian",
                "ja" to "Japanese",
                "ko" to "Korean",
                "zh" to "Chinese",
                "vi" to "Vietnamese",
                "th" to "Thai",
                "id" to "Indonesian",
                "ar" to "Arabic",
                "hi" to "Hindi",
                "tr" to "Turkish",
                "nl" to "Dutch",
                "pl" to "Polish"
            )
    }

    // The online manager is constructed with the service, even when the user
    // stays offline. Do not allocate language-ID resources until online is used.
    private val languageIdentifier = LazyInFlightResource(
        createResource = { LanguageIdentification.getClient() },
        closeResource = { identifier -> runCatching { identifier.close() } }
    )

    private val requestSlots = Semaphore(MAX_CONCURRENT_REQUESTS)
    private val cancellableHttpRequest = CancellableHttpRequest()

    data class OnlineTranslationResult(
        val detectedSourceLanguage: String?,
        val translatedText: String
    )

    /**
     * Detect the source language and translate it to the selected target.
     */
    suspend fun detectSourceLanguage(texts: List<String>): String? =
        withContext(Dispatchers.IO) {
            val samples = LanguageIdentificationSamplePolicy.buildRegionSamples(texts)
            if (samples.isEmpty()) return@withContext null

            val candidates = mutableListOf<LanguageIdentificationPageConsensusPolicy.Candidate>()
            for (sample in samples) {
                if (TranslationScriptDetectionPolicy.hasMixedKanaAndHangul(sample)) continue
                val detected = detectScriptLanguage(sample)
                    ?: if (TranslationScriptDetectionPolicy.isHanDominantWithoutKanaOrHangul(sample)) {
                        null
                    } else {
                        identifyLanguageTag(
                            sample,
                            minTopConfidence = LanguageIdentificationPageConsensusPolicy
                            .minimumTopConfidenceForRegion(sample.count(Char::isLetter)),
                            minConfidenceMargin = LanguageIdentificationPageConsensusPolicy.MIN_REGION_CONFIDENCE_MARGIN
                        )
                    }
                    ?: continue

                // Only language tags accepted by this provider may cast a page vote.
                val canonicalCode = normalizeLanguage(detected) ?: continue
                candidates += LanguageIdentificationPageConsensusPolicy.Candidate(
                    languageCode = canonicalCode,
                    letterCount = sample.count(Char::isLetter)
                )
            }

            LanguageIdentificationPageConsensusPolicy.select(candidates)
                ?.let(::normalizeLanguage)
        }

    suspend fun translate(
        text: String,
        targetLanguageCode: String,
        sourceLanguageHint: String? = null,
        sourceLanguageOverride: String? = null
    ): OnlineTranslationResult? =
        withContext(Dispatchers.IO) {

            val cleanText = text
                .replace("\u0000", "")
                .trim()

            if (cleanText.isBlank()) {
                return@withContext null
            }

            // Script ranges are more reliable than statistical language ID for
            // short CJK dialogue. For short Latin bubbles, use the page-level
            // language hint instead of allowing a one-word false English result.
            val pageHint = normalizeLanguage(sourceLanguageHint)
            val forcedSourceLanguage = normalizeLanguage(sourceLanguageOverride)
            val usePageHint = pageHint != null &&
                LanguageIdentificationSamplePolicy.shouldUsePageHint(cleanText)
            val lineLanguageGuess = if (forcedSourceLanguage != null || usePageHint) {
                null
            } else {
                identifyLanguage(cleanText)
            }
            val sourceLanguage = TranslationSourceLanguagePolicy.resolve(
                text = cleanText,
                scriptLanguage = detectScriptLanguage(cleanText),
                pageLanguageHint = pageHint,
                lineLanguageGuess = lineLanguageGuess,
                sourceLanguageOverride = forcedSourceLanguage
            ) ?: return@withContext null

            val targetLanguage =
                normalizeLanguage(targetLanguageCode)
                    ?: return@withContext null

            /*
             * No overlay is needed when the requested language already matches
             * the detected source language.
             */
            if (sourceLanguage == targetLanguage) {
                return@withContext null
            }

            /*
             * MyMemory has a byte limit, so split large OCR results.
             */
            val chunks =
                Utf8TextChunker.split(
                    text = cleanText,
                    maxBytes = MAX_QUERY_BYTES
                )

            if (chunks.isEmpty()) {
                return@withContext null
            }

            // Independent chunks can be translated concurrently. Keep the
            // concurrency small enough to avoid hammering the public endpoint.
            val translatedParts = coroutineScope {
                chunks.map { chunk ->
                    async(Dispatchers.IO) {
                        requestSlots.withPermit {
                            translateChunk(
                                text = chunk,
                                sourceLanguage = sourceLanguage,
                                targetLanguage = targetLanguage
                            )
                        }
                    }
                }.awaitAll()
            }

            if (translatedParts.any { it.isNullOrBlank() }) {
                return@withContext null
            }

            val result = OnlineTranslationResult(
                detectedSourceLanguage = sourceLanguage,
                translatedText = translatedParts
                    .joinToString(" ")
                    .trim()
            )
            result
        }

    private fun normalizeLanguage(code: String?): String? =
        LanguageCodePolicy.normalizeForOnlineProvider(code)

    private suspend fun identifyLanguage(text: String): String? =
        normalizeLanguage(identifyLanguageTag(text))

    private suspend fun identifyLanguageTag(
        text: String,
        minTopConfidence: Float = LanguageIdentificationConfidencePolicy.MIN_TOP_CONFIDENCE,
        minConfidenceMargin: Float = LanguageIdentificationConfidencePolicy.MIN_CONFIDENCE_MARGIN
    ): String? = try {
        languageIdentifier.withLease { identifier ->
            LanguageIdentificationConfidencePolicy.select(
                identifier.identifyPossibleLanguages(text).awaitToCompletionOnCancellation()
                    .map { candidate ->
                        LanguageIdentificationConfidencePolicy.Candidate(
                            languageTag = candidate.languageTag,
                            confidence = candidate.confidence
                        )
                    },
                minTopConfidence = minTopConfidence,
                minConfidenceMargin = minConfidenceMargin
            )
        }
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (_: Exception) {
        null
    }

    /**
     * Fallback language detection for short manga text.
     *
     * ML Kit can sometimes return "und" when the OCR text
     * is very short, such as:
     *
     * "こんにちは"
     * "ありがとう"
     * "안녕"
     * "你好"
     */
    private fun detectScriptLanguage(text: String): String? =
        TranslationScriptDetectionPolicy.detectLanguageCode(text)

    /**
     * Send one translation request to MyMemory.
     */
    private suspend fun translateChunk(
        text: String,
        sourceLanguage: String,
        targetLanguage: String
    ): String? {

        val encodedText =
            URLEncoder.encode(
                text,
                StandardCharsets.UTF_8.name()
            )

        val languagePair =
            "$sourceLanguage|$targetLanguage"

        val encodedLanguagePair =
            URLEncoder.encode(
                languagePair,
                StandardCharsets.UTF_8.name()
            )

        val requestUrl =
            "$ENDPOINT" +
                "?q=$encodedText" +
                "&langpair=$encodedLanguagePair" +
                "&mt=1"

        repeat(3) { attempt ->
            val response = try {
                cancellableHttpRequest.execute(URL(requestUrl)) {
                    requestMethod = "GET"
                    connectTimeout = TIMEOUT_MS
                    readTimeout = TIMEOUT_MS
                    useCaches = false
                    setRequestProperty("Accept", "application/json")
                    setRequestProperty("User-Agent", "IRISORA/1.0")

                    val code = responseCode
                    val body = if (code in 200..299) {
                        inputStream.use { responseStream ->
                            BoundedHttpResponseReader.readUtf8(
                                responseStream,
                                MAX_RESPONSE_BYTES
                            )
                        }
                    } else {
                        ""
                    }
                    code to body
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: TranslationResponseTooLargeException) {
                return null
            } catch (_: Exception) {
                null
            }

            var malformedResponse = false
            if (response != null && response.first in 200..299) {
                if (response.second.isBlank()) return null

                val translated = try {
                    val json = JSONObject(response.second)
                    if (json.optInt("responseStatus", 0) != 200) return null
                    json.optJSONObject("responseData")
                        ?.optString("translatedText", "")
                        ?.trim()
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    malformedResponse = true
                    null
                }

                if (!translated.isNullOrBlank()) return translated
                if (!malformedResponse) return null
            }

            // Retry timeouts, network interruptions, malformed responses,
            // rate limits, and 5xx. Do not retry client errors or provider-declared failures.
            val responseCode = response?.first
            val retryable = malformedResponse ||
                response == null ||
                responseCode == 408 ||
                responseCode == 429 ||
                (responseCode != null && responseCode >= 500)

            if (!retryable) return null

            if (attempt < 2) {
                delay(350L * (attempt + 1))
            }
        }
        return null
    }

    /**
     * Release ML Kit resources.
     */
    fun close() {
        languageIdentifier.close()
    }
}
