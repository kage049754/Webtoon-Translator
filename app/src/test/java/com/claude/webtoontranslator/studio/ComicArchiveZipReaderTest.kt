package com.claude.webtoontranslator.studio

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlin.random.Random
import kotlinx.coroutines.Job
import kotlinx.coroutines.CancellationException
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class ComicArchiveZipReaderTest {

    @Test
    fun generatedArchivePagesRoundTripByTheirStableEntryOrdinal() {
        val pages = (0 until 40).map { index ->
            "chapter/page-${index.toString().padStart(3, '0')}.png" to
                pngFixture(8 + (index % 17))
        }
        val archive = createArchive(*pages.toTypedArray())
        val index = ComicArchiveZipReader.index(ByteArrayInputStream(archive))

        assertEquals(pages.size, index.pages.size)
        pages.forEachIndexed { pageIndex, (_, expectedBytes) ->
            assertArrayEquals(
                "page=$pageIndex",
                expectedBytes,
                ComicArchiveZipReader.readPage(
                    ByteArrayInputStream(archive),
                    index.pages[pageIndex]
                )
            )
        }
    }

    @Test
    fun generatedArchiveIndexesRespectExactAndOneUnderResourceLimits() {
        val random = Random(0xA2C41)

        repeat(120) { sample ->
            val pages = List(random.nextInt(2, 8)) { page ->
                "volume-$sample/chapter-page-$page.png" to
                    pngFixture(random.nextInt(20, 250))
            }
            val archive = createArchive(*pages.toTypedArray())
            val archiveBytes = archive.size.toLong()
            val pageCount = pages.size
            val totalUncompressedBytes = pages.sumOf { it.second.size.toLong() }
            val largestEntryBytes = pages.maxOf { it.second.size.toLong() }
            val longestEntryName = pages.maxOf { it.first.length }

            val exactLimits = ComicArchiveLimits(
                maxArchiveBytes = archiveBytes,
                maxEntries = pageCount,
                maxPages = pageCount,
                maxEntryBytes = largestEntryBytes,
                maxTotalUncompressedBytes = totalUncompressedBytes,
                maxEntryNameCharacters = longestEntryName
            )
            val exactIndex = ComicArchiveZipReader.index(
                ByteArrayInputStream(archive),
                exactLimits
            )

            assertEquals("sample=$sample page count at exact limits", pageCount, exactIndex.pages.size)
            assertEquals(
                "sample=$sample total expanded bytes at exact limits",
                totalUncompressedBytes,
                exactIndex.totalUncompressedBytes
            )

            fun assertRejected(label: String, limits: ComicArchiveLimits) {
                assertThrows(
                    "sample=$sample $label one-under boundary",
                    ComicArchiveLimitExceededException::class.java
                ) {
                    ComicArchiveZipReader.index(ByteArrayInputStream(archive), limits)
                }
            }

            assertRejected(
                "compressed archive bytes",
                exactLimits.copy(maxArchiveBytes = archiveBytes - 1L)
            )
            assertRejected(
                "entry count",
                exactLimits.copy(maxEntries = pageCount - 1)
            )
            assertRejected(
                "page count",
                exactLimits.copy(maxPages = pageCount - 1)
            )
            assertRejected(
                "expanded entry bytes",
                exactLimits.copy(maxEntryBytes = largestEntryBytes - 1L)
            )
            assertRejected(
                "total expanded bytes",
                exactLimits.copy(maxTotalUncompressedBytes = totalUncompressedBytes - 1L)
            )
            assertRejected(
                "entry-name characters",
                exactLimits.copy(maxEntryNameCharacters = longestEntryName - 1)
            )
        }
    }

    @Test
    fun indexesSupportedImageEntriesInArchiveOrderWithoutRetainingPageBytes() {
        val firstPng = pngFixture(16)
        val secondWebp = webpFixture(18)
        val bytes = createArchive(
            "ComicInfo.xml" to "metadata".toByteArray(),
            "chapter/page-01.png" to firstPng,
            "notes.txt" to "ignored".toByteArray(),
            "chapter/page-02.webp" to secondWebp
        )

        val index = ComicArchiveZipReader.index(ByteArrayInputStream(bytes))

        assertEquals(2, index.pages.size)
        assertEquals(1, index.pages[0].entryOrdinal)
        assertEquals("page-01.png", index.pages[0].displayName)
        assertEquals(ComicArchiveImageFormat.PNG, index.pages[0].format)
        assertEquals(firstPng.size.toLong(), index.pages[0].sizeBytes)
        assertEquals(3, index.pages[1].entryOrdinal)
        assertEquals(ComicArchiveImageFormat.WEBP, index.pages[1].format)
        assertEquals(
            ("metadata".length + firstPng.size + "ignored".length + secondWebp.size).toLong(),
            index.totalUncompressedBytes
        )
    }

    @Test
    fun clearsIndexScratchBuffersAfterSuccessfulArchiveIndexing() {
        val archive = createArchive(
            "page.png" to pngFixture(64),
            "notes.txt" to "ephemeral archive text".toByteArray()
        )
        val allocated = mutableListOf<ByteArray>()

        val index = ComicArchiveZipReader.index(
            input = ByteArrayInputStream(archive),
            limits = ComicArchiveLimits(),
            allocateScratchBuffer = { size -> ByteArray(size).also(allocated::add) },
            onScratchBytesRead = { _, _ -> }
        )

        assertEquals(1, index.pages.size)
        assertTrue("Entry, signature, and trailing-data scratch buffers were observed", allocated.size >= 5)
        assertTrue(
            "All archive-index scratch buffers must be cleared on success",
            allocated.all { bytes -> bytes.all { it == 0.toByte() } }
        )
    }

    @Test
    fun clearsIndexScratchBuffersWhenArchiveScanIsCancelled() {
        val archive = createArchive("page.png" to pngFixture(128))
        val job = Job()
        val allocated = mutableListOf<ByteArray>()
        var copiedBytes = 0

        assertThrows(CancellationException::class.java) {
            ComicArchiveZipReader.index(
                input = CancellationAwareArchiveInputStream(ByteArrayInputStream(archive), job),
                limits = ComicArchiveLimits(),
                allocateScratchBuffer = { size -> ByteArray(size).also(allocated::add) },
                onScratchBytesRead = { _, count ->
                    copiedBytes += count
                    job.cancel()
                }
            )
        }

        assertTrue("Cancellation occurs after archive bytes have been inflated", copiedBytes > 0)
        assertTrue("Index scratch buffers were allocated before cancellation", allocated.isNotEmpty())
        assertTrue(
            "All archive-index scratch buffers must be cleared after cancellation",
            allocated.all { bytes -> bytes.all { it == 0.toByte() } }
        )
    }

    @Test
    fun readPageReturnsOnlyTheRequestedPageBytes() {
        val first = jpegFixture(20)
        val second = pngFixture(24)
        val bytes = createArchive(
            "page.jpg" to first,
            "page.png" to second
        )
        val index = ComicArchiveZipReader.index(ByteArrayInputStream(bytes))

        val loaded = ComicArchiveZipReader.readPage(
            ByteArrayInputStream(bytes),
            index.pages[1]
        )

        assertArrayEquals(second, loaded)
    }

    @Test
    fun duplicateEntryNamesRemainAddressableByOrdinal() {
        val first = pngFixture(13)
        val second = pngFixture(19)
        val uniqueNamesArchive = createArchive(
            "page.png" to first,
            "copy.png" to second
        )
        // ZipOutputStream rejects duplicate names. Replacing the same-length
        // UTF-8 name in both local and central directory records creates a
        // valid duplicate-name archive without altering compressed payloads.
        val bytes = replaceAscii(uniqueNamesArchive, "copy.png", "page.png")
        val index = ComicArchiveZipReader.index(ByteArrayInputStream(bytes))

        assertEquals(2, index.pages.size)
        assertEquals(index.pages[0].entryName, index.pages[1].entryName)
        assertArrayEquals(
            second,
            ComicArchiveZipReader.readPage(ByteArrayInputStream(bytes), index.pages[1])
        )
    }

    @Test
    fun rejectsFilesWhoseExtensionAndImageSignatureDoNotMatch() {
        val bytes = createArchive(
            "looks-like-image.png" to "not a png".toByteArray(),
            "image.txt" to pngFixture(10),
            "real.jpg" to jpegFixture(12)
        )

        val index = ComicArchiveZipReader.index(ByteArrayInputStream(bytes))

        assertEquals(1, index.pages.size)
        assertEquals("real.jpg", index.pages.single().displayName)
        assertEquals(ComicArchiveImageFormat.JPEG, index.pages.single().format)
    }

    @Test
    fun ignoresDirectoryEntries() {
        val bytes = createArchive(
            "chapter/" to byteArrayOf(),
            "chapter/page.png" to pngFixture(12)
        )

        val index = ComicArchiveZipReader.index(ByteArrayInputStream(bytes))

        assertEquals(1, index.pages.size)
        assertEquals(1, index.pages.single().entryOrdinal)
    }

    @Test
    fun recognizesCbzAndZipMimeTypesWithoutAcceptingOtherDocuments() {
        assertTrue(ComicArchiveZipReader.supportsArchive("MANGA.CBZ", "application/vnd.comicbook+zip"))
        assertTrue(ComicArchiveZipReader.supportsArchive("chapter.zip", "application/zip"))
        assertTrue(ComicArchiveZipReader.supportsArchive("chapter.cbz", null))
        assertFalse(ComicArchiveZipReader.supportsArchive("chapter.pdf", "application/pdf"))
        assertFalse(ComicArchiveZipReader.supportsArchive("chapter.zip", "application/pdf"))
    }

    @Test
    fun stripsArchiveFoldersAndControlCharactersFromDisplayNames() {
        val bytes = createArchive(
            "folder/..\\chapter/pa\u0000ge.png" to pngFixture(12)
        )

        val page = ComicArchiveZipReader.index(ByteArrayInputStream(bytes)).pages.single()

        assertEquals("page.png", page.displayName)
    }

    @Test(expected = ComicArchiveLimitExceededException::class)
    fun rejectsArchivesWithTooManyEntries() {
        val bytes = createArchive(
            "one.txt" to byteArrayOf(1),
            "two.txt" to byteArrayOf(2)
        )

        ComicArchiveZipReader.index(
            ByteArrayInputStream(bytes),
            ComicArchiveLimits(maxEntries = 1)
        )
    }

    @Test(expected = ComicArchiveLimitExceededException::class)
    fun rejectsArchivesWithTooManyPages() {
        val bytes = createArchive(
            "one.png" to pngFixture(12),
            "two.png" to pngFixture(12)
        )

        ComicArchiveZipReader.index(
            ByteArrayInputStream(bytes),
            ComicArchiveLimits(maxPages = 1)
        )
    }

    @Test(expected = ComicArchiveLimitExceededException::class)
    fun rejectsEntriesLargerThanThePerEntryLimit() {
        val bytes = createArchive("page.png" to pngFixture(40))

        ComicArchiveZipReader.index(
            ByteArrayInputStream(bytes),
            ComicArchiveLimits(maxEntryBytes = 16)
        )
    }

    @Test(expected = ComicArchiveLimitExceededException::class)
    fun rejectsArchivesThatExpandBeyondTheTotalLimit() {
        val bytes = createArchive(
            "one.txt" to ByteArray(20) { 1 },
            "two.txt" to ByteArray(20) { 2 }
        )

        ComicArchiveZipReader.index(
            ByteArrayInputStream(bytes),
            ComicArchiveLimits(maxTotalUncompressedBytes = 30)
        )
    }

    @Test(expected = ComicArchiveLimitExceededException::class)
    fun rejectsCompressedArchivesLargerThanTheInputLimit() {
        val bytes = createArchive("page.png" to pngFixture(200))

        ComicArchiveZipReader.index(
            ByteArrayInputStream(bytes),
            ComicArchiveLimits(maxArchiveBytes = 32)
        )
    }

    @Test(expected = ComicArchiveLimitExceededException::class)
    fun indexCountsCentralDirectoryAndTrailingBytesInArchiveLimit() {
        val entries = (0 until 100).map { index ->
            "metadata-$index.txt" to ByteArray(8) { index.toByte() }
        }.toTypedArray()
        val archive = createArchive(*entries)
        val paddedArchive = archive + ByteArray(1_024)

        ComicArchiveZipReader.index(
            ByteArrayInputStream(paddedArchive),
            ComicArchiveLimits(maxArchiveBytes = archive.size.toLong())
        )
    }

    @Test(expected = ComicArchiveLimitExceededException::class)
    fun readPageCountsCentralDirectoryAndTrailingBytesInArchiveLimit() {
        val archive = createArchive("page.png" to pngFixture(12))
        val page = ComicArchiveZipReader.index(ByteArrayInputStream(archive)).pages.single()
        val paddedArchive = archive + ByteArray(1_024)

        ComicArchiveZipReader.readPage(
            ByteArrayInputStream(paddedArchive),
            page,
            ComicArchiveLimits(maxArchiveBytes = archive.size.toLong())
        )
    }

    @Test(expected = ComicArchiveLimitExceededException::class)
    fun readPageAppliesLimitsToEntriesSkippedBeforeTheSelectedPage() {
        val bytes = createArchive(
            "large.txt" to ByteArray(40) { 1 },
            "page.png" to pngFixture(12)
        )
        val index = ComicArchiveZipReader.index(
            ByteArrayInputStream(bytes),
            ComicArchiveLimits(maxEntryBytes = 64)
        )

        ComicArchiveZipReader.readPage(
            ByteArrayInputStream(bytes),
            index.pages.single(),
            ComicArchiveLimits(maxEntryBytes = 16)
        )
    }

    @Test(expected = ComicArchiveLimitExceededException::class)
    fun readPageAppliesLimitsToEntriesAfterTheSelectedPage() {
        val bytes = createArchive(
            "page.png" to pngFixture(12),
            "large.txt" to ByteArray(40) { 1 }
        )
        val index = ComicArchiveZipReader.index(
            ByteArrayInputStream(bytes),
            ComicArchiveLimits(maxEntryBytes = 64)
        )

        ComicArchiveZipReader.readPage(
            ByteArrayInputStream(bytes),
            index.pages.single(),
            ComicArchiveLimits(maxEntryBytes = 16)
        )
    }

    @Test(expected = java.io.IOException::class)
    fun rejectsAnIndexedPageWhenTheArchiveEntryNameChanges() {
        val firstArchive = createArchive("page.png" to pngFixture(12))
        val indexedPage = ComicArchiveZipReader.index(ByteArrayInputStream(firstArchive)).pages.single()
        val changedArchive = createArchive("renamed.png" to pngFixture(12))

        ComicArchiveZipReader.readPage(ByteArrayInputStream(changedArchive), indexedPage)
    }

    @Test
    fun emptyArchivesProduceAnEmptyIndex() {
        val index = ComicArchiveZipReader.index(ByteArrayInputStream(createArchive()))

        assertTrue(index.pages.isEmpty())
        assertEquals(0L, index.totalUncompressedBytes)
    }

    @Test
    fun transfersSelectedPageBufferOnlyAfterTheWholeArchiveIsValidated() {
        val expected = pngFixture(32)
        val archive = createArchive("page.png" to expected)
        val page = ComicArchiveZipReader.index(ByteArrayInputStream(archive)).pages.single()
        var allocated: ByteArray? = null

        val returned = ComicArchiveZipReader.readPage(
            input = ByteArrayInputStream(archive),
            page = page,
            limits = ComicArchiveLimits(),
            allocateOutputBuffer = { size -> ByteArray(size).also { allocated = it } },
            onPageBytesCopied = { _, _ -> }
        )

        assertSame("The page buffer is transferred without a second copy", allocated, returned)
        assertArrayEquals(expected, returned)
    }

    @Test
    fun clearsSelectedPageBufferWhenALaterArchiveEntryExceedsLimits() {
        val expected = pngFixture(32)
        val archive = createArchive(
            "page.png" to expected,
            "oversized-metadata.txt" to ByteArray(128) { 7 }
        )
        val index = ComicArchiveZipReader.index(
            ByteArrayInputStream(archive),
            ComicArchiveLimits(maxEntryBytes = 256)
        )
        var allocated: ByteArray? = null
        var bytesWritten = 0

        assertThrows(ComicArchiveLimitExceededException::class.java) {
            ComicArchiveZipReader.readPage(
                input = ByteArrayInputStream(archive),
                page = index.pages.single(),
                limits = ComicArchiveLimits(maxEntryBytes = 64),
                allocateOutputBuffer = { size -> ByteArray(size).also { allocated = it } },
                onPageBytesCopied = { _, written -> bytesWritten = written }
            )
        }

        assertTrue("The selected page was actually copied before the later-entry failure", bytesWritten > 0)
        assertNotNull("The selected page buffer was allocated", allocated)
        assertTrue(
            "Failed archive validation must clear the selected page bytes",
            allocated!!.all { it == 0.toByte() }
        )
    }

    @Test
    fun clearsPartiallyReadSelectedPageBufferWhenArchiveReadIsCancelled() {
        val expected = pngFixture(4_096)
        val archive = createArchive("page.png" to expected)
        val page = ComicArchiveZipReader.index(ByteArrayInputStream(archive)).pages.single()
        val job = Job()
        var allocated: ByteArray? = null
        var bytesWritten = 0

        assertThrows(CancellationException::class.java) {
            ComicArchiveZipReader.readPage(
                input = CancellationAwareArchiveInputStream(ByteArrayInputStream(archive), job),
                page = page,
                limits = ComicArchiveLimits(),
                allocateOutputBuffer = { size -> ByteArray(size).also { allocated = it } },
                onPageBytesCopied = { _, written ->
                    bytesWritten = written
                    job.cancel()
                }
            )
        }

        assertTrue("Cancellation was triggered after bytes had entered the page buffer", bytesWritten > 0)
        assertNotNull("The selected page buffer was allocated", allocated)
        assertTrue(
            "Cancelled archive reads must clear the partial page buffer",
            allocated!!.all { it == 0.toByte() }
        )
    }

    private fun replaceAscii(source: ByteArray, from: String, to: String): ByteArray {
        require(from.length == to.length)
        val result = source.copyOf()
        val fromBytes = from.toByteArray(Charsets.UTF_8)
        val toBytes = to.toByteArray(Charsets.UTF_8)
        var offset = 0
        while (offset <= result.size - fromBytes.size) {
            val matches = fromBytes.indices.all { index ->
                result[offset + index] == fromBytes[index]
            }
            if (matches) {
                System.arraycopy(toBytes, 0, result, offset, toBytes.size)
                offset += toBytes.size
            } else {
                offset++
            }
        }
        return result
    }

    private fun createArchive(vararg entries: Pair<String, ByteArray>): ByteArray {
        val output = ByteArrayOutputStream()
        ZipOutputStream(output).use { zip ->
            entries.forEach { (name, contents) ->
                zip.putNextEntry(ZipEntry(name))
                zip.write(contents)
                zip.closeEntry()
            }
        }
        return output.toByteArray()
    }

    private fun pngFixture(payloadBytes: Int): ByteArray =
        byteArrayOf(
            0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A
        ) + ByteArray(payloadBytes) { it.toByte() }

    private fun jpegFixture(payloadBytes: Int): ByteArray =
        byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte()) +
            ByteArray(payloadBytes) { it.toByte() }

    private fun webpFixture(payloadBytes: Int): ByteArray {
        val payload = ByteArray(payloadBytes) { it.toByte() }
        val riffSize = payload.size + 4
        return byteArrayOf(
            0x52, 0x49, 0x46, 0x46,
            riffSize.toByte(), 0, 0, 0,
            0x57, 0x45, 0x42, 0x50
        ) + payload
    }
}
