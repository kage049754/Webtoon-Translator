package com.claude.webtoontranslator.ocr

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class Utf8TextChunkerTest {
    @Test
    fun splitsCjkTextWithinUtf8ByteLimit() {
        val chunks = Utf8TextChunker.split("你好世界", maxBytes = 9)

        assertEquals(listOf("你好世", "界"), chunks)
        assertTrue(chunks.all { it.toByteArray(Charsets.UTF_8).size <= 9 })
    }

    @Test
    fun neverSplitsUtf16SurrogatePairs() {
        val chunks = Utf8TextChunker.split("😀😃😄", maxBytes = 4)

        assertEquals(listOf("😀", "😃", "😄"), chunks)
        assertTrue(chunks.all { it.toByteArray(Charsets.UTF_8).size <= 4 })
    }

    @Test
    fun prefersWhitespaceBoundariesWhenAWordFits() {
        assertEquals(
            listOf("hello", "world"),
            Utf8TextChunker.split("hello world", maxBytes = 8)
        )
    }

    @Test
    fun splitsLongUnbrokenCjkTextWithoutExceedingByteLimit() {
        val source = "漢".repeat(400)
        val chunks = Utf8TextChunker.split(source, maxBytes = 450)

        assertTrue(chunks.size > 1)
        assertEquals(source, chunks.joinToString(""))
        assertTrue(chunks.all { it.toByteArray(Charsets.UTF_8).size <= 450 })
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsByteLimitSmallerThanOneCodePoint() {
        Utf8TextChunker.split("😀", maxBytes = 3)
    }
}
