package com.claude.webtoontranslator.studio

import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlin.random.Random
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class ComicArchivePageBufferCleanupTest {

    @Test
    fun clearsPartiallyFilledSelectedPageBufferWhenReadingFails() {
        val pageBytes = pngFixture(ByteArray(256 * 1024).also { Random(0xB0FF).nextBytes(it) })
        val archive = createArchive("page.png" to pageBytes)
        val page = ComicArchiveZipReader.index(archive.inputStream()).pages.single()
        var allocated: ByteArray? = null

        assertThrows(IOException::class.java) {
            ComicArchiveZipReader.readPage(
                input = FailAfterBytesInputStream(archive, failAfterBytes = 4_096),
                page = page,
                pageBufferFactory = { size ->
                    ByteArray(size) { SENTINEL }.also { allocated = it }
                }
            )
        }

        assertNotNull("The selected page buffer should have been allocated", allocated)
        assertTrue(
            "Every byte in the abandoned selected-page buffer must be zeroed",
            allocated!!.all { it == 0.toByte() }
        )
    }

    @Test
    fun clearsPartiallyFilledSelectedPageBufferWhenCoroutineCancellationInterruptsRead() {
        val pageBytes = pngFixture(ByteArray(256 * 1024).also { Random(0xCA11).nextBytes(it) })
        val archive = createArchive("page.png" to pageBytes)
        val page = ComicArchiveZipReader.index(archive.inputStream()).pages.single()
        val job = Job()
        var allocated: ByteArray? = null
        val input = CancellationAwareArchiveInputStream(
            CancellingAfterBytesInputStream(archive, job, cancelAfterBytes = 4_096),
            job
        )

        assertThrows(CancellationException::class.java) {
            ComicArchiveZipReader.readPage(
                input = input,
                page = page,
                pageBufferFactory = { size ->
                    ByteArray(size) { SENTINEL }.also { allocated = it }
                }
            )
        }

        assertNotNull("The selected page buffer should have been allocated", allocated)
        assertTrue(
            "Cancellation must zero the partially filled selected-page buffer",
            allocated!!.all { it == 0.toByte() }
        )
    }

    @Test
    fun clearsCompletedPageBufferWhenALaterArchiveEntryFails() {
        val firstPage = pngFixture(ByteArray(128) { it.toByte() })
        val laterEntry = ByteArray(256 * 1024).also { Random(0xFA11).nextBytes(it) }
        val archive = createArchive(
            "page.png" to firstPage,
            "later.bin" to laterEntry
        )
        val page = ComicArchiveZipReader.index(archive.inputStream()).pages.single()
        var allocated: ByteArray? = null

        assertThrows(IOException::class.java) {
            ComicArchiveZipReader.readPage(
                input = FailAfterBytesInputStream(archive, failAfterBytes = 4_096),
                page = page,
                pageBufferFactory = { size ->
                    ByteArray(size) { SENTINEL }.also { allocated = it }
                }
            )
        }

        assertNotNull("The selected page buffer should have been allocated", allocated)
        assertTrue(
            "A later archive failure must zero an already completed selected-page buffer",
            allocated!!.all { it == 0.toByte() }
        )
    }

    private class FailAfterBytesInputStream(
        private val source: ByteArray,
        private val failAfterBytes: Int,
        private val maxChunkBytes: Int = 64
    ) : InputStream() {
        private var offset = 0

        override fun read(): Int {
            if (offset >= failAfterBytes) throw IOException("synthetic archive read failure")
            if (offset >= source.size) return -1
            return source[offset++].toInt() and 0xFF
        }

        override fun read(target: ByteArray, targetOffset: Int, length: Int): Int {
            if (length == 0) return 0
            if (offset >= failAfterBytes) throw IOException("synthetic archive read failure")
            if (offset >= source.size) return -1
            val count = minOf(length, maxChunkBytes, failAfterBytes - offset, source.size - offset)
            source.copyInto(
                destination = target,
                destinationOffset = targetOffset,
                startIndex = offset,
                endIndex = offset + count
            )
            offset += count
            return count
        }
    }

    private class CancellingAfterBytesInputStream(
        private val source: ByteArray,
        private val job: Job,
        private val cancelAfterBytes: Int,
        private val maxChunkBytes: Int = 64
    ) : InputStream() {
        private var offset = 0

        override fun read(): Int {
            if (offset >= source.size) return -1
            val value = source[offset++].toInt() and 0xFF
            if (offset >= cancelAfterBytes) job.cancel()
            return value
        }

        override fun read(target: ByteArray, targetOffset: Int, length: Int): Int {
            if (length == 0) return 0
            if (offset >= source.size) return -1
            val count = minOf(length, maxChunkBytes, source.size - offset)
            source.copyInto(
                destination = target,
                destinationOffset = targetOffset,
                startIndex = offset,
                endIndex = offset + count
            )
            offset += count
            if (offset >= cancelAfterBytes) job.cancel()
            return count
        }
    }

    private fun createArchive(vararg entries: Pair<String, ByteArray>): ByteArray =
        ByteArrayOutputStream().use { output ->
            ZipOutputStream(output).use { zip ->
                entries.forEach { (name, bytes) ->
                    zip.putNextEntry(ZipEntry(name))
                    zip.write(bytes)
                    zip.closeEntry()
                }
            }
            output.toByteArray()
        }

    private fun pngFixture(payload: ByteArray): ByteArray =
        byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A) + payload

    private companion object {
        const val SENTINEL: Byte = 0x5A
    }
}
