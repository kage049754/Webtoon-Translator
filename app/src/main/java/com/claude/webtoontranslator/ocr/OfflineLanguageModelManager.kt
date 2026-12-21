package com.claude.webtoontranslator.ocr

import com.google.mlkit.common.model.DownloadConditions
import com.google.mlkit.common.model.RemoteModelManager
import com.google.mlkit.nl.translate.TranslateLanguage
import com.google.mlkit.nl.translate.TranslateRemoteModel
import java.util.Locale
import kotlinx.coroutines.tasks.await

/**
 * Manages optional source-language packs for offline translation into English.
 * Only languages supported by the app's current OCR scripts are shown.
 */
class OfflineLanguageModelManager {
    data class LanguageOption(val code: String, val label: String, val mlKitCode: String)

    private val remoteModelManager = RemoteModelManager.getInstance()

    private val supportedLanguageCodes = OfflineLanguageCatalog.sourceLanguageCodes(
        availableLanguageCodes = TranslateLanguage.getAllLanguages(),
        targetLanguageCode = TranslateLanguage.ENGLISH
    ).toSet()

    val languages: List<LanguageOption> = supportedLanguageCodes
        .map { code ->
            val label = Locale.forLanguageTag(code)
                .getDisplayLanguage(Locale.getDefault())
                .ifBlank { code.uppercase(Locale.ROOT) }
                .replaceFirstChar { character ->
                    if (character.isLowerCase()) character.titlecase(Locale.getDefault()) else character.toString()
                }
            LanguageOption(code = code, label = label, mlKitCode = code)
        }
        .sortedBy { it.label.lowercase(Locale.ROOT) }

    private fun model(language: LanguageOption) =
        TranslateRemoteModel.Builder(language.mlKitCode).build()

    /** One model-manager query avoids serially checking every language pack. */
    suspend fun installedLanguages(): Set<String> =
        preserveCancellationOrDefault(defaultValue = emptySet()) {
            remoteModelManager
                .getDownloadedModels(TranslateRemoteModel::class.java)
                .await()
                .map { it.language }
                .filter { it in supportedLanguageCodes }
                .toSet()
        }

    /** Download only on Wi-Fi by default; actual model sizes are managed by ML Kit. */
    suspend fun install(languageCode: String) {
        val language = languages.firstOrNull { it.code == languageCode }
            ?: throw IllegalArgumentException("Unsupported offline language")
        val conditions = DownloadConditions.Builder()
            .requireWifi()
            .build()
        remoteModelManager.download(model(language), conditions).await()
    }

    suspend fun remove(languageCode: String) {
        val language = languages.firstOrNull { it.code == languageCode }
            ?: throw IllegalArgumentException("Unsupported offline language")
        remoteModelManager.deleteDownloadedModel(model(language)).await()
    }
}
