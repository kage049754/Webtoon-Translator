package com.claude.webtoontranslator.ocr

import java.io.ByteArrayInputStream
import java.io.InputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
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

    @Test
    fun acceptsMultibyteUtf8ResponseAtTheExactByteLimit() {
        val response = "漫画翻訳 — 안녕하세요"
        val encoded = response.toByteArray(Charsets.UTF_8)

        val decoded = BoundedHttpResponseReader.readUtf8(
            ByteArrayInputStream(encoded),
            maxBytes = encoded.size
        )

        assertEquals(response, decoded)
    }

    @Test
    fun readsOnlyOneBytePastTheLimitBeforeRejectingAnOversizedResponse() {
        val input = CountingInputStream(ByteArray(32 * 1024) { 'x'.code.toByte() })

        assertThrows(TranslationResponseTooLargeException::class.java) {
            BoundedHttpResponseReader.readUtf8(input, maxBytes = 32)
        }

        // The reader needs one extra byte to prove the body is oversized.
        // It must not consume another 4 KiB buffer from the provider socket.
        assertEquals(33, input.bytesRead)
    }

    @Test
    fun handlesShortReadsWithoutLosingUtf8Content() {
        val response = "こんにちは🙂 — short chunks"
        val input = ChunkedInputStream(response.toByteArray(Charsets.UTF_8), maxChunkSize = 2)

        assertEquals(
            response,
            BoundedHttpResponseReader.readUtf8(input, maxBytes = 128)
        )
    }

    @Test
    fun rejectsResponseExceedingByteLimit() {
        assertThrows(TranslationResponseTooLargeException::class.java) {
            BoundedHttpResponseReader.readUtf8(
                ByteArrayInputStream(ByteArray(33) { 'x'.code.toByte() }),
                maxBytes = 32
            )
        }
    }

    @Test
    fun rejectsNonPositiveLimit() {
        assertThrows(IllegalArgumentException::class.java) {
            BoundedHttpResponseReader.readUtf8(ByteArrayInputStream(byteArrayOf(1)), maxBytes = 0)
        }
    }

    private class CountingInputStream(private val bytes: ByteArray) : InputStream() {
        private var offset = 0
        var bytesRead: Int = 0
            private set

        override fun read(): Int {
            if (offset >= bytes.size) return -1
            bytesRead++
            return bytes[offset++].toInt() and 0xFF
        }

        override fun read(buffer: ByteArray, byteOffset: Int, byteCount: Int): Int {
            if (byteCount == 0) return 0
            if (offset >= bytes.size) return -1
            val count = minOf(byteCount, bytes.size - offset)
            bytes.copyInto(buffer, byteOffset, offset, offset + count)
            offset += count
            bytesRead += count
            return count
        }
    }

    private class ChunkedInputStream(
        private val bytes: ByteArray,
        private val maxChunkSize: Int
    ) : InputStream() {
        private var offset = 0

        override fun read(): Int {
            if (offset >= bytes.size) return -1
            return bytes[offset++].toInt() and 0xFF
        }

        override fun read(buffer: ByteArray, byteOffset: Int, byteCount: Int): Int {
            if (byteCount == 0) return 0
            if (offset >= bytes.size) return -1
            val count = minOf(byteCount, maxChunkSize, bytes.size - offset)
            bytes.copyInto(buffer, byteOffset, offset, offset + count)
            offset += count
            return count
        }
    }
}
