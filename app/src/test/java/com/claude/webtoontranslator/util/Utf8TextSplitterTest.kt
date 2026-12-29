package com.claude.webtoontranslator.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class Utf8TextSplitterTest {
    @Test fun preservesUnicodeAndRespectsByteLimit() {
        val text = "你好世界🙂こんにちは🙂안녕하세요"
        val chunks = Utf8TextSplitter.split(text, 8)
        assertEquals(text, chunks.joinToString(""))
        assertTrue(chunks.all { it.toByteArray(Charsets.UTF_8).size <= 8 })
    }

    @Test fun prefersNaturalBoundaries() {
        assertEquals(listOf("hello ", "world"), Utf8TextSplitter.split("hello world", 8))
    }

    @Test fun handlesEmptyAndShortInput() {
        assertTrue(Utf8TextSplitter.split("", 4).isEmpty())
        assertEquals(listOf("abc"), Utf8TextSplitter.split("abc", 4))
    }
}
