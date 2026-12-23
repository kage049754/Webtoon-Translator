package com.claude.webtoontranslator.studio

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import java.util.concurrent.atomic.AtomicReference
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

 
    @Test
    fun clearsTheSelectedPageBufferWhenArchiveReadingIsCancelled() {
        val pageBytes = byteArrayOf(
            0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A
        ) + ByteArray(64 * 1024) { (it * 31).toByte() }
        val archive = ByteArrayOutputStream().use { output ->
            ZipOutputStream(output).use { zip ->
                zip.putNextEntry(ZipEntry("page.png"))
                zip.write(pageBytes)
                zip.closeEntry()
            }
            output.toByteArray()
        }
        val page = ComicArchiveZipReader.index(ByteArrayInputStream(archive)).pages.single()
        val job = Job()
        val captured = AtomicReference<ByteArray?>(null)
        val input = CancellationAwareArchiveInputStream(ByteArrayInputStream(archive), job)

        var cancelled = false
        try {
            ComicArchiveZipReader.readPage(
                input,
                page,
                onPageBufferAllocated = { buffer ->
                    captured.set(buffer)
                    job.cancel()
                }
            )
        } catch (_: CancellationException) {
            cancelled = true
        }

        assertTrue("Cancellation should abort archive page decompression", cancelled)
        val allocated = captured.get()
        assertTrue("Selected page buffer was not allocated", allocated != null)
        assertTrue("Cancelled archive page bytes were not cleared", allocated!!.all { it == 0.toByte() })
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
