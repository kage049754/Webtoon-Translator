package com.claude.webtoontranslator.ocr

import org.junit.Assert.assertEquals
import org.junit.Test

class OfflineLanguageCatalogTest {
    @Test
    fun onlyOffersSupportedOcrScriptsAndAvailableTranslationModels() {
        val languages = OfflineLanguageCatalog.sourceLanguageCodes(
            availableLanguageCodes = listOf(
                "en", "es", "fr", "de", "zh", "ja", "ko", "hi", "ar", "ru",
                "tl", "eo", "cy", "ES", "unknown"
            ),
            targetLanguageCode = "en"
        )

        assertEquals(
            listOf("de", "es", "fr", "hi", "ja", "ko", "tl", "zh"),
            languages
        )
    }

    @Test
    fun removesDuplicatesNormalizesCaseAndExcludesTargetLanguage() {
        val languages = OfflineLanguageCatalog.sourceLanguageCodes(
            availableLanguageCodes = listOf("EN", "en", "ES", "es", "FR"),
            targetLanguageCode = "en"
        )

        assertEquals(listOf("es", "fr"), languages)
    }
}
