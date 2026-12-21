package com.claude.webtoontranslator.ocr

import com.google.mlkit.common.model.DownloadConditions
import com.google.mlkit.common.model.RemoteModelManager
import com.google.mlkit.nl.languageid.LanguageIdentification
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

/**
 * Offline manga translation.
 *
 * Uses script-aware language detection and lazily opens on-device translators
 * only for language models that the user has installed.
 */
class TranslationManager {

    private val languageIdentifier = LanguageIdentification.getClient()
    private val translators = ConcurrentHashMap<String, Translator>()
    private val modelReady = ConcurrentHashMap.newKeySet<String>()
    // OCR can produce many independent bubbles. Bound native translation/model
    // work so dense pages do not start an unbounded number of ML Kit requests.
    private val translationSlots = MlKitTranslationConcurrencyGate(maxConcurrent = 2)

    private val supportedSources = setOf(
        TranslateLanguage.KOREAN,
        TranslateLanguage.JAPANESE,
        TranslateLanguage.CHINESE,
        TranslateLanguage.SPANISH,
        TranslateLanguage.FRENCH,
        TranslateLanguage.ENGLISH
    )

    /** Download only when the user explicitly requests offline language setup. */
    suspend fun preDownloadModels() {
        val conditions = DownloadConditions.Builder().build()
        coroutineScope {
            supportedSources
                .filter { it != TranslateLanguage.ENGLISH }
                .map { language ->
                    async {
                        translationSlots.withPermit {
                            getOrCreateTranslator(language)
                                .downloadModelIfNeeded(conditions)
                                .await()
                            modelReady += language
                        }
                    }
                }
                .awaitAll()
        }
    }

    private fun getOrCreateTranslator(sourceLanguage: String): Translator =
        translators.computeIfAbsent(sourceLanguage) { _ ->
            val options = TranslatorOptions.Builder()
                .setSourceLanguage(sourceLanguage)
                .setTargetLanguage(TranslateLanguage.ENGLISH)
                .build()
            Translation.getClient(options)
        }

    suspend fun detectAndTranslate(text: String): TranslationResult? =
        translationSlots.withPermit { detectAndTranslateWithPermit(text) }

    private suspend fun detectAndTranslateWithPermit(text: String): TranslationResult? {
        val cleanText = normalizeText(text)
        if (cleanText.isBlank()) return null

        // Script detection is immediate and more reliable for short manga
        // snippets. Use ML Kit language identification only for Latin text.
        val language = detectScriptLanguage(cleanText) ?: run {
            val detected = try {
                languageIdentifier.identifyLanguage(cleanText).await()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                "und"
            }
            mapToMlKitLanguage(detected)
        } ?: return null

        if (language == TranslateLanguage.ENGLISH || language !in supportedSources) {
            return null
        }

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

            val translated = translator.translate(cleanText).await()
                .replace(Regex("\\s{2,}"), " ")
                .trim()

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

    private fun mapToMlKitLanguage(code: String): String? = when (code) {
        "ko" -> TranslateLanguage.KOREAN
        "ja" -> TranslateLanguage.JAPANESE
        "zh" -> TranslateLanguage.CHINESE
        "es" -> TranslateLanguage.SPANISH
        "fr" -> TranslateLanguage.FRENCH
        "en" -> TranslateLanguage.ENGLISH
        else -> null
    }

    private fun detectScriptLanguage(text: String): String? =
        TranslationScriptDetectionPolicy.detectLanguageCode(text)
            ?.let(::mapToMlKitLanguage)

    fun close() {
        closeEachSafely(listOf(languageIdentifier)) { it.close() }
        closeEachSafely(translators.values) { it.close() }
        translators.clear()
        modelReady.clear()
    }

    data class TranslationResult(
        val sourceLanguage: String,
        val translatedText: String
    )
}
