package com.claude.webtoontranslator.studio

import java.io.ByteArrayInputStream
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ComicArchiveCancellationInputStreamTest {
    @Test
    fun forwardsReadsWhileTheSessionIsActive() {
        val source = CountingInputStream(byteArrayOf(7, 8, 9))
        val job = Job()
        val input = CancellationAwareArchiveInputStream(source, job)

        assertEquals(7, input.read())
        assertEquals(1, source.readCalls)

        job.cancel()
        input.close()
    }

    @Test
    fun stopsSingleByteReadsAfterCancellationWithoutTouchingTheSource() {
        val source = CountingInputStream(byteArrayOf(1, 2, 3))
        val job = Job()
        val input = CancellationAwareArchiveInputStream(source, job)
        job.cancel()

        var cancelled = false
        try {
            input.read()
        } catch (_: CancellationException) {
            cancelled = true
        }

        assertTrue("A cancelled archive session must not continue reading", cancelled)
        assertEquals(0, source.readCalls)
        input.close()
    }

    @Test
    fun stopsBufferedReadsAfterCancellationWithoutTouchingTheSource() {
        val source = CountingInputStream(byteArrayOf(1, 2, 3))
        val job = Job()
        val input = CancellationAwareArchiveInputStream(source, job)
        job.cancel()

        var cancelled = false
        try {
            input.read(ByteArray(3), 0, 3)
        } catch (_: CancellationException) {
            cancelled = true
        }

        assertTrue("A cancelled archive session must not continue decompressing", cancelled)
        assertEquals(0, source.readCalls)
        input.close()
    }

    private class CountingInputStream(bytes: ByteArray) : ByteArrayInputStream(bytes) {
        var readCalls = 0

        override fun read(): Int {
            readCalls++
            return super.read()
        }

        override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
            readCalls++
            return super.read(buffer, offset, length)
        }
    }
}
