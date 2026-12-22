package com.claude.webtoontranslator.ocr

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class OfflineTranslationLanguagePolicyTest {
    private val supported = setOf("de", "es", "fr", "ja", "ko", "tl", "zh")

    @Test
    fun normalizesRegionalAndScriptLanguageTags() {
        assertEquals("fr", OfflineTranslationLanguagePolicy.normalizeSourceCode("fr-FR", supported))
        assertEquals("zh", OfflineTranslationLanguagePolicy.normalizeSourceCode("zh-Hans", supported))
    }

    @Test
    fun mapsFilipinoOcrAliasToTranslationSdkCode() {
        assertEquals("tl", OfflineTranslationLanguagePolicy.normalizeSourceCode("fil", supported))
    }

    @Test
    fun excludesTargetLanguageAndUnsupportedScripts() {
        assertNull(OfflineTranslationLanguagePolicy.normalizeSourceCode("en-US", supported))
        assertNull(OfflineTranslationLanguagePolicy.normalizeSourceCode("ar", supported))
        assertNull(OfflineTranslationLanguagePolicy.normalizeSourceCode("ar-Latn", supported))
        assertNull(OfflineTranslationLanguagePolicy.normalizeSourceCode("und", supported))
        assertNull(OfflineTranslationLanguagePolicy.normalizeSourceCode(null, supported))
    }

    @Test
    fun normalizesWhitespaceAndCase() {
        assertEquals("de", OfflineTranslationLanguagePolicy.normalizeSourceCode(" DE ", supported))
    }
}
