package com.claude.webtoontranslator.ocr

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LanguageCodePolicyTest {
    @Test fun normalizesRegionalLanguageTags() {
        assertEquals("ja", LanguageCodePolicy.normalizeForOnlineProvider("ja-JP"))
        assertEquals("zh", LanguageCodePolicy.normalizeForOnlineProvider("zh-Hant"))
        assertEquals("en", LanguageCodePolicy.normalizeForOnlineProvider("en_US"))
    }

    @Test fun mapsFilipinoThreeLetterAliasToProviderCode() {
        assertEquals("tl", LanguageCodePolicy.normalizeForOnlineProvider("fil"))
        assertEquals("tl", LanguageCodePolicy.normalizeForOnlineProvider("fil-PH"))
    }

    @Test fun rejectsUndeterminedAndNonLanguageScriptCodes() {
        assertNull(LanguageCodePolicy.normalizeForOnlineProvider(null))
        assertNull(LanguageCodePolicy.normalizeForOnlineProvider("und"))
        assertNull(LanguageCodePolicy.normalizeForOnlineProvider("Latn"))
    }
}
