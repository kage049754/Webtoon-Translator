package com.claude.webtoontranslator.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TranslationHelpersTest {
    @Test fun scriptHintsDoNotTreatLatinAsEnglish() {
        assertNull(ScriptLanguageHint.detect("bonjour"))
        assertNull(ScriptLanguageHint.detect("hola"))
        assertEquals("ko", ScriptLanguageHint.detect("안녕하세요"))
        assertEquals("ja", ScriptLanguageHint.detect("漢字かな"))
        assertEquals("zh", ScriptLanguageHint.detect("你好"))
    }

    @Test fun glossaryIgnoresIncompleteLines() {
        val result = GlossaryParser.parse("王 = King\ninvalid\n猫 = Cat\n = empty\nword = ")
        assertEquals(mapOf("王" to "King", "猫" to "Cat"), result)
    }

    @Test fun translationsRejectEmptyUnchangedAndCorruptText() {
        assertFalse(TranslationTextValidator.isUsable("你好", null))
        assertFalse(TranslationTextValidator.isUsable("你好", "你好"))
        assertFalse(TranslationTextValidator.isUsable("你好", "!!!!"))
        assertFalse(TranslationTextValidator.isUsable("你好", "a".repeat(100)))
        assertTrue(TranslationTextValidator.isUsable("你好", "Hello!"))
        assertTrue(TranslationTextValidator.isUsable("네", "Yes"))
    }
}
