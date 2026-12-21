package com.claude.webtoontranslator.ocr

import java.io.ByteArrayInputStream
import org.junit.Assert.assertEquals
import org.junit.Test

class BoundedHttpResponseReaderTest {
    @Test
    fun decodesUtf8ResponseWithinLimit() {
        val response = "こんにちは — hello"
        val decoded = BoundedHttpResponseReader.readUtf8(
            ByteArrayInputStream(response.toByteArray(Charsets.UTF_8)),
            maxBytes = 128
        )

        assertEquals(response, decoded)
    }

    @Test(expected = TranslationResponseTooLargeException::class)
    fun rejectsResponseExceedingByteLimit() {
        BoundedHttpResponseReader.readUtf8(
            ByteArrayInputStream(ByteArray(33) { 'x'.code.toByte() }),
            maxBytes = 32
        )
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsNonPositiveLimit() {
        BoundedHttpResponseReader.readUtf8(ByteArrayInputStream(byteArrayOf(1)), maxBytes = 0)
    }
}
