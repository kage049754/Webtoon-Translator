package com.claude.webtoontranslator.studio

import kotlinx.coroutines.CancellationException
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test

class EncodedArchivePageBytesTest {
    @Test
    fun clearsTheExactEncodedArrayAfterSuccessfulDecode() {
        val expected = byteArrayOf(1, 2, 3, 4, 5)
        val encoded = expected.copyOf()

        val decodedSize = consumeAndClearArchivePageBytes(encoded) { temporary ->
            assertArrayEquals(expected, temporary)
            temporary.size
        }

        assertEquals(expected.size, decodedSize)
        assertArrayEquals(ByteArray(expected.size), encoded)
    }

    @Test
    fun clearsTheEncodedArrayWhenDecodeFails() {
        val encoded = byteArrayOf(9, 8, 7, 6)

        try {
            consumeAndClearArchivePageBytes(encoded) {
                throw IllegalStateException("simulated page decode failure")
            }
        } catch (failure: IllegalStateException) {
            assertEquals("simulated page decode failure", failure.message)
        }

        assertArrayEquals(ByteArray(4), encoded)
    }

    @Test
    fun clearsTheEncodedArrayWhenSessionIsCancelled() {
        val encoded = byteArrayOf(5, 4, 3, 2)
        val cancellation = CancellationException("translation session ended")

        try {
            consumeAndClearArchivePageBytes(encoded) {
                throw cancellation
            }
        } catch (failure: CancellationException) {
            assertSame(cancellation, failure)
        }

        assertArrayEquals(ByteArray(4), encoded)
    }
}
