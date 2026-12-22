package com.claude.webtoontranslator.ocr

import com.google.mlkit.common.model.DownloadConditions
import com.google.mlkit.common.model.RemoteModelManager
import com.google.mlkit.nl.languageid.LanguageIdentification
import com.claude.webtoontranslator.util.InFlightResourceRetainer
import com.claude.webtoontranslator.util.LazyInFlightResource
import com.claude.webtoontranslator.util.withLease
import com.google.mlkit.nl.translate.TranslateLanguage
import com.google.mlkit.nl.translate.TranslateRemoteModel
import com.google.mlkit.nl.translate.Translation
import com.google.mlkit.nl.translate.Translator
import com.google.mlkit.nl.translate.TranslatorOptions
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.tasks.await
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Offline manga translation.
 *
 * Uses script-aware language detection and lazily opens on-device translators
 * only for language models that the user has installed.
 */
class TranslationManager {

    // Most comic pages use distinctive CJK scripts, which do not need the
    // statistical language-ID client. Keep it unallocated until Latin text needs it.
    private val languageIdentifier = LazyInFlightResource(
        createResource = { LanguageIdentification.getClient() },
        closeResource = { identifier -> runCatching { identifier.close() } }
    )
    private val translatorRetainer = InFlightResourceRetainer<Translator>(
        closeResource = { translator -> runCatching { translator.close() } }
    )
    private val closed = AtomicBoolean(false)
    private val translators = ConcurrentHashMap<String, Translator>()
    private val modelReady = ConcurrentHashMap.newKeySet<String>()
    // OCR can produce many independent bubbles. Bound native translation/model
    // work so dense pages do not start an unbounded number of ML Kit requests.
    private val translationSlots = MlKitTranslationConcurrencyGate(maxConcurrent = 2)

    private val supportedSourceLanguageCodes = OfflineLanguageCatalog
        .sourceLanguageCodes(
            availableLanguageCodes = TranslateLanguage.getAllLanguages(),
            targetLanguageCode = TranslateLanguage.ENGLISH
        )
        .toSet()

    private val supportedSources = supportedSourceLanguageCodes
        .mapNotNull(TranslateLanguage::fromLanguageTag)
        .toSet()

    /**
     * Installs only languages explicitly selected by the caller.
     * Model packs are downloaded over Wi-Fi to avoid unexpected mobile-data use.
     */
    suspend fun preDownloadModels(languageCodes: Set<String>) {
        val selectedSources = languageCodes
            .mapNotNull(::mapToMlKitLanguage)
            .filter { it != TranslateLanguage.ENGLISH }
            .distinct()

        val conditions = DownloadConditions.Builder()
            .requireWifi()
            .build()
        coroutineScope {
            selectedSources.map { language ->
                async {
                    translationSlots.withPermit {
                        val translator = getOrCreateTranslator(language)
                        translatorRetainer.withLease(translator) {
                            translator.downloadModelIfNeeded(conditions)
                                .awaitToCompletionOnCancellation()
                        }
                        modelReady += language
                    }
                }
            }.awaitAll()
        }
    }

    private fun getOrCreateTranslator(sourceLanguage: String): Translator {
        check(!closed.get()) { "TranslationManager is closed" }
        val translator = translators.computeIfAbsent(sourceLanguage) { _ ->
            val options = TranslatorOptions.Builder()
                .setSourceLanguage(sourceLanguage)
                .setTargetLanguage(TranslateLanguage.ENGLISH)
                .build()
            Translation.getClient(options)
        }
        if (closed.get()) {
            translatorRetainer.retire(translator)
            throw IllegalStateException("TranslationManager is closed")
        }
        return translator
    }

    /**
     * Build a page hint only when independent OCR regions agree. ML Kit's
     * confidence distribution describes one input string as one language;
     * combining multilingual bubbles can create false page-wide certainty.
     */
    suspend fun detectSourceLanguage(texts: List<String>): String? {
        val samples = LanguageIdentificationSamplePolicy.buildRegionSamples(texts)
        if (samples.isEmpty()) return null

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

            // Unsupported language tags must not cast a page-consensus vote.
            val canonicalCode = normalizeDetectedLanguageCode(detected) ?: continue
            candidates += LanguageIdentificationPageConsensusPolicy.Candidate(
                languageCode = canonicalCode,
                letterCount = sample.count(Char::isLetter)
            )
        }

        return LanguageIdentificationPageConsensusPolicy.select(candidates)
            ?.let(::normalizeDetectedLanguageCode)
    }

    suspend fun detectAndTranslate(
        text: String,
        sourceLanguageHint: String? = null,
        sourceLanguageOverride: String? = null
    ): TranslationResult? = translationSlots.withPermit {
        detectAndTranslateWithPermit(text, sourceLanguageHint, sourceLanguageOverride)
    }

    private suspend fun detectAndTranslateWithPermit(
        text: String,
        sourceLanguageHint: String?,
        sourceLanguageOverride: String?
    ): TranslationResult? {
        val cleanText = normalizeText(text)
        if (cleanText.isBlank()) return null

        // Distinctive scripts are authoritative. Latin snippets borrow a page-level
        // hint when they are too short for reliable stand-alone language identification.
        val scriptLanguage = detectScriptLanguage(cleanText)
        val pageHint = normalizeDetectedLanguageCode(sourceLanguageHint)
        val forcedSourceLanguage = normalizeDetectedLanguageCode(sourceLanguageOverride)
        val usePageHint = pageHint != null &&
            LanguageIdentificationSamplePolicy.shouldUsePageHint(cleanText)
        val lineLanguageGuess = if (forcedSourceLanguage != null || usePageHint) {
            null
        } else {
            identifyLanguageCode(cleanText)
        }
        val sourceLanguageCode = TranslationSourceLanguagePolicy.resolve(
            text = cleanText,
            scriptLanguage = scriptLanguage,
            pageLanguageHint = pageHint,
            lineLanguageGuess = lineLanguageGuess,
            sourceLanguageOverride = forcedSourceLanguage
        ) ?: return null
        if (sourceLanguageCode == TranslateLanguage.ENGLISH) return null
        val language = mapToMlKitLanguage(sourceLanguageCode) ?: return null
        if (language !in supportedSources) return null

        return try {
            val translator = getOrCreateTranslator(language)

            if (language !in modelReady) {
                // Respect the user's per-language offline model choices. Do not
                // silently download a model that was never installed or removed.
                val installed = try {
                    RemoteModelManager.getInstance()
                        .isModelDownloaded(TranslateRemoteModel.Builder(language).build())
                        .await()
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    false
                }
                if (!installed) return null
                modelReady += language
            }

            val translated = translatorRetainer.withLease(translator) {
                translator.translate(cleanText).awaitToCompletionOnCancellation()
            }.replace(Regex("\\s{2,}"), " ").trim()

            if (translated.isBlank()) return null

            val result = TranslationResult(
                sourceLanguage = language,
                translatedText = translated,
            )
            result
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            null
        }
    }

    private fun normalizeText(text: String): String =
        text.replace("\u0000", "")
            .replace(Regex("[\\t\\r\\n]+"), " ")
            .replace(Regex("\\s{2,}"), " ")
            .trim()

    private fun mapToMlKitLanguage(code: String): String? {
        val normalized = OfflineTranslationLanguagePolicy.normalizeSourceCode(
            detectedCode = code,
            supportedSourceCodes = supportedSourceLanguageCodes
        ) ?: return null
        return TranslateLanguage.fromLanguageTag(normalized)
    }

    private fun detectScriptLanguage(text: String): String? =
        TranslationScriptDetectionPolicy.detectLanguageCode(text)

    private suspend fun identifyLanguageCode(text: String): String? =
        normalizeDetectedLanguageCode(identifyLanguageTag(text))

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

    private fun normalizeDetectedLanguageCode(code: String?): String? =
        OfflineTranslationLanguagePolicy.normalizeSourceCode(
            detectedCode = code,
            supportedSourceCodes = supportedSourceLanguageCodes + TranslateLanguage.ENGLISH,
            targetLanguageCode = ""
        )

    fun close() {
        if (!closed.compareAndSet(false, true)) return
        languageIdentifier.close()
        translators.values.toList().forEach { translator ->
            translatorRetainer.retire(translator)
        }
        translators.clear()
        modelReady.clear()
    }

    data class TranslationResult(
        val sourceLanguage: String,
        val translatedText: String
    )
}
