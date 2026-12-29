package com.claude.webtoontranslator.ocr

import com.claude.webtoontranslator.util.ScriptLanguageHint
import com.google.mlkit.common.model.RemoteModelManager
import com.google.mlkit.nl.languageid.LanguageIdentification
import com.google.mlkit.nl.translate.TranslateLanguage
import com.google.mlkit.nl.translate.TranslateRemoteModel
import com.google.mlkit.nl.translate.Translation
import com.google.mlkit.nl.translate.Translator
import com.google.mlkit.nl.translate.TranslatorOptions
import kotlinx.coroutines.tasks.await
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

/**
 * Offline manga translation.
 *
 * Adds script fallback for short OCR snippets and a process-local translation
 * memory so repeated names/phrases are translated consistently during a chapter.
 */
class TranslationManager {

    private val languageIdentifier = LanguageIdentification.getClient()
    private val translators = ConcurrentHashMap<String, Translator>()
    private val modelReady = ConcurrentHashMap.newKeySet<String>()
    private val memory = ConcurrentHashMap<String, TranslationResult>()

    private val supportedSources = setOf(
        TranslateLanguage.KOREAN,
        TranslateLanguage.JAPANESE,
        TranslateLanguage.CHINESE,
        TranslateLanguage.SPANISH,
        TranslateLanguage.FRENCH,
        TranslateLanguage.ENGLISH
    )

    private fun getOrCreateTranslator(sourceLanguage: String): Translator =
        translators.getOrPut(sourceLanguage) {
            val options = TranslatorOptions.Builder()
                .setSourceLanguage(sourceLanguage)
                .setTargetLanguage(TranslateLanguage.ENGLISH)
                .build()
            Translation.getClient(options)
        }

    suspend fun detectAndTranslate(text: String, sourceHint: String = "auto"): TranslationResult? {
        val cleanText = normalizeText(text)
        if (cleanText.isBlank()) return null

        // Kana and Hangul provide strong hints. Identify Latin and Han text
        // with ML Kit before falling back to the Han hint.
        val script = ScriptLanguageHint.detect(cleanText)
        val language = (if (sourceHint != "auto") {
            mapToMlKitLanguage(sourceHint)
        } else if (script == TranslateLanguage.JAPANESE || script == TranslateLanguage.KOREAN) {
            script
        } else {
            val detected = try {
                languageIdentifier.identifyLanguage(cleanText).await()
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (_: Exception) {
                "und"
            }
            mapToMlKitLanguage(detected) ?: script?.takeIf { it == TranslateLanguage.CHINESE }
        }) ?: return null

        if (language == TranslateLanguage.ENGLISH || language !in supportedSources) {
            return null
        }

        val key = "${language}|${cleanText.lowercase(Locale.ROOT)}"
        memory[key]?.let { return it.copy(fromMemory = true) }

        return try {
            val translator = getOrCreateTranslator(language)

            if (language !in modelReady) {
                // Respect the user's per-language offline model choices. Do not
                // silently download a model that was never installed or removed.
                val installed = try {
                    RemoteModelManager.getInstance()
                        .isModelDownloaded(TranslateRemoteModel.Builder(language).build())
                        .await()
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
                fromMemory = false
            )
            if (memory.size >= 512) memory.keys.firstOrNull()?.let { memory.remove(it) }
            memory[key] = result
            result
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (_: Exception) {
            modelReady.remove(language)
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

    fun clearMemory() {
        memory.clear()
    }

    fun close() {
        languageIdentifier.close()
        translators.values.forEach { it.close() }
        translators.clear()
        modelReady.clear()
        memory.clear()
    }

    data class TranslationResult(
        val sourceLanguage: String,
        val translatedText: String,
        val fromMemory: Boolean = false
    )
}
