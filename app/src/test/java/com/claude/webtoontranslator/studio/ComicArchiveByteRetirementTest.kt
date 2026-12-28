package com.claude.webtoontranslator.studio

import java.io.IOException
import kotlinx.coroutines.CancellationException
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class ComicArchiveByteRetirementTest {
    @Test
    fun clearsEncodedPageAfterSuccessfulDecodeAction() {
        val source = byteArrayOf(9, 8, 7, 6)
        val expected = source.copyOf()

        val result = withClearedArchivePageBytes(source) { encoded ->
            assertSame(source, encoded)
            assertArrayEquals(expected, encoded)
            "decoded"
        }

        assertEquals("decoded", result)
        assertTrue(source.all { it == 0.toByte() })
    }

    @Test
    fun clearsEncodedPageWhenDecodeActionThrows() {
        val source = byteArrayOf(5, 4, 3, 2)
        val failure = IOException("synthetic decoder failure")

        val thrown = org.junit.Assert.assertThrows(IOException::class.java) {
            withClearedArchivePageBytes(source) {
                throw failure
            }
        }

        assertSame(failure, thrown)
        assertTrue(source.all { it == 0.toByte() })
    }

    @Test
    fun clearsEncodedPageWhenDecodeActionIsCancelled() {
        val source = byteArrayOf(1, 3, 5, 7)
        val cancellation = CancellationException("synthetic archive session cancellation")

        val thrown = org.junit.Assert.assertThrows(CancellationException::class.java) {
            withClearedArchivePageBytes(source) {
                throw cancellation
            }
        }

        assertSame(cancellation, thrown)
        assertTrue(source.all { it == 0.toByte() })
    }
}
