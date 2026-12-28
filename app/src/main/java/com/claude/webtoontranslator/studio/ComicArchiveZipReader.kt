package com.claude.webtoontranslator.studio

import java.io.ByteArrayOutputStream
import java.io.FilterInputStream
import java.io.IOException
import java.io.InputStream
import java.util.Locale
import java.util.zip.ZipInputStream

/** Image encodings accepted as individual pages in an ephemeral comic archive. */
internal enum class ComicArchiveImageFormat {
    JPEG,
    PNG,
    WEBP
}

/**
 * Metadata only. No page bytes, file path, or content copy is retained by the index.
 *
 * [entryOrdinal] identifies the entry's position in the ZIP stream, so duplicate
 * filenames remain distinguishable without extracting any entry to disk.
 */
internal data class ComicArchivePage(
    val entryOrdinal: Int,
    val entryName: String,
    val displayName: String,
    val sizeBytes: Long,
    val format: ComicArchiveImageFormat
)

internal data class ComicArchiveIndex(
    val pages: List<ComicArchivePage>,
    val totalUncompressedBytes: Long
)

/** Conservative resource limits applied while scanning and reading an archive. */
internal data class ComicArchiveLimits(
    val maxArchiveBytes: Long = 256L * 1024L * 1024L,
    val maxEntries: Int = 2_048,
    val maxPages: Int = 500,
    val maxEntryBytes: Long = 32L * 1024L * 1024L,
    val maxTotalUncompressedBytes: Long = 768L * 1024L * 1024L,
    val maxEntryNameCharacters: Int = 1_024
) {
    init {
        require(maxArchiveBytes > 0L)
        require(maxEntries > 0)
        require(maxPages > 0)
        require(maxEntryBytes > 0L)
        require(maxTotalUncompressedBytes > 0L)
        require(maxEntryNameCharacters > 0)
    }
}

internal class ComicArchiveLimitExceededException(message: String) : IOException(message)

/**
 * Reads ZIP/CBZ archives as a bounded stream.
 *
 * This class never extracts entries, creates files, or stores page bytes in the
 * returned index. Callers reopen the picker URI and use [readPage] when a page
 * is actually needed. The caller remains responsible for keeping the URI and
 * index only in the active in-memory session.
 */
internal object ComicArchiveZipReader {
    private val supportedArchiveMimeTypes = setOf(
        "application/zip",
        "application/x-zip-compressed",
        "application/vnd.comicbook+zip",
        "application/x-cbz",
        "application/octet-stream"
    )

    fun supportsArchive(displayName: String, mimeType: String?): Boolean {
        val extension = displayName
            .substringAfterLast('/', displayName)
            .substringAfterLast('\\', displayName)
            .substringAfterLast('.', "")
            .lowercase(Locale.ROOT)

        if (extension != "zip" && extension != "cbz") return false
        val normalizedMimeType = mimeType?.substringBefore(';')?.trim()?.lowercase(Locale.ROOT)
        return normalizedMimeType.isNullOrEmpty() || normalizedMimeType in supportedArchiveMimeTypes
    }

    /**
     * Scans the archive and retains only ordered page metadata.
     *
     * Every entry is streamed and counted, including non-image entries, so an
     * archive cannot hide oversized data in ignored files. Image candidates are
     * accepted only when both their filename extension and file signature match.
     */
    @Throws(IOException::class)
    fun index(
        input: InputStream,
        limits: ComicArchiveLimits = ComicArchiveLimits()
    ): ComicArchiveIndex = index(
        input = input,
        limits = limits,
        allocateScratchBuffer = { size -> ByteArray(size) },
        onScratchBytesRead = { _, _ -> }
    )

    /**
     * The scratch allocator and read observer keep transient-byte retirement testable.
     * Production callers use the default overload above.
     */
    @Throws(IOException::class)
    internal fun index(
        input: InputStream,
        limits: ComicArchiveLimits,
        allocateScratchBuffer: (Int) -> ByteArray,
        onScratchBytesRead: (ByteArray, Int) -> Unit
    ): ComicArchiveIndex {
        val pages = mutableListOf<ComicArchivePage>()
        var entryOrdinal = 0
        var totalUncompressedBytes = 0L

        MaxBytesInputStream(input, limits.maxArchiveBytes).use { boundedInput ->
            ZipInputStream(NonClosingInputStream(boundedInput)).use { zip ->
                while (true) {
                    val entry = zip.nextEntry ?: break
                    if (entryOrdinal >= limits.maxEntries) {
                        throw ComicArchiveLimitExceededException("Archive contains too many entries")
                    }

                    val ordinal = entryOrdinal++
                    if (entry.name.length > limits.maxEntryNameCharacters) {
                        throw ComicArchiveLimitExceededException("Archive entry name is too long")
                    }

                    val format = if (entry.isDirectory) null else formatForName(entry.name)
                    val header = allocateScratchBuffer(12)
                    var buffer: ByteArray? = null
                    try {
                        require(header.size == 12) { "Archive signature buffer has an unexpected size" }
                        val scratch = allocateScratchBuffer(BUFFER_SIZE)
                        buffer = scratch
                        require(scratch.size == BUFFER_SIZE) {
                            "Archive scratch buffer has an unexpected size"
                        }
                        var headerBytes = 0
                        var entrySize = 0L

                        while (true) {
                            val count = zip.read(scratch)
                            if (count < 0) break
                            if (count == 0) continue
                            onScratchBytesRead(scratch, count)

                            entrySize = checkedAddWithinLimit(
                                entrySize,
                                count.toLong(),
                                limits.maxEntryBytes,
                                "An archive entry exceeds the page-size safety limit"
                            )
                            totalUncompressedBytes = checkedAddWithinLimit(
                                totalUncompressedBytes,
                                count.toLong(),
                                limits.maxTotalUncompressedBytes,
                                "Archive expands beyond the total uncompressed-size limit"
                            )

                            if (headerBytes < header.size) {
                                val copyCount = minOf(count, header.size - headerBytes)
                                System.arraycopy(scratch, 0, header, headerBytes, copyCount)
                                headerBytes += copyCount
                            }
                        }
                        zip.closeEntry()

                        if (format != null && hasSignature(format, header, headerBytes)) {
                            pages += ComicArchivePage(
                                entryOrdinal = ordinal,
                                entryName = entry.name,
                                displayName = safeDisplayName(entry.name),
                                sizeBytes = entrySize,
                                format = format
                            )
                            if (pages.size > limits.maxPages) {
                                throw ComicArchiveLimitExceededException("Archive contains too many comic pages")
                            }
                        }
                    } finally {
                        buffer?.fill(0)
                        header.fill(0)
                    }
                }
            }
            // ZipInputStream stops at the central-directory signature. Drain
            // the remaining source bytes too, so trailing/central-directory data
            // is included in the compressed archive-size limit.
            drainRemainingBytes(boundedInput, allocateScratchBuffer)
        }

        return ComicArchiveIndex(
            pages = pages.toList(),
            totalUncompressedBytes = totalUncompressedBytes
        )
    }

    /**
     * Opens one indexed page by ordinal and returns its compressed-entry bytes.
     *
     * Earlier entries are drained through the same per-entry and total-size
     * checks. Only the selected page is accumulated in memory; nothing is
     * written to app storage or extracted using the ZIP entry name.
     */
    @Throws(IOException::class)
    fun readPage(
        input: InputStream,
        page: ComicArchivePage,
        limits: ComicArchiveLimits = ComicArchiveLimits()
    ): ByteArray = readPage(
        input = input,
        page = page,
        limits = limits,
        allocateOutputBuffer = { size -> ByteArray(size) },
        onPageBytesCopied = { _, _ -> }
    )

    /**
     * The injectable allocator/copy observer keep ownership boundaries testable.
     * Production callers use the default overload above.
     */
    internal fun readPage(
        input: InputStream,
        page: ComicArchivePage,
        limits: ComicArchiveLimits,
        allocateOutputBuffer: (Int) -> ByteArray,
        onPageBytesCopied: (ByteArray, Int) -> Unit
    ): ByteArray {
        require(page.entryOrdinal >= 0) { "Page ordinal must not be negative" }
        if (page.entryOrdinal >= limits.maxEntries) {
            throw ComicArchiveLimitExceededException("Selected page ordinal exceeds the archive entry limit")
        }
        if (page.sizeBytes < 3L || page.sizeBytes > limits.maxEntryBytes ||
            page.sizeBytes > Int.MAX_VALUE.toLong()
        ) {
            throw ComicArchiveLimitExceededException("Selected page exceeds the page-size safety limit")
        }

        var totalUncompressedBytes = 0L
        var entryOrdinal = 0
        var pageCount = 0
        var selectedBytes: ByteArray? = null
        var selectedBuffer: ByteArray? = null
        var selectedBufferTransferred = false
        val buffer = ByteArray(BUFFER_SIZE)
        val header = ByteArray(12)

        try {
            MaxBytesInputStream(input, limits.maxArchiveBytes).use { boundedInput ->
                ZipInputStream(NonClosingInputStream(boundedInput)).use { zip ->
                    while (true) {
                        val entry = zip.nextEntry ?: break
                        if (entryOrdinal >= limits.maxEntries) {
                            throw ComicArchiveLimitExceededException("Archive contains too many entries")
                        }

                        val ordinal = entryOrdinal++
                        if (entry.name.length > limits.maxEntryNameCharacters) {
                            throw ComicArchiveLimitExceededException("Archive entry name is too long")
                        }

                        val selected = ordinal == page.entryOrdinal
                        if (selected && (entry.isDirectory || entry.name != page.entryName)) {
                            throw IOException("Selected archive page no longer matches the indexed entry")
                        }

                        val format = if (entry.isDirectory) null else formatForName(entry.name)
                        if (selected && format != page.format) {
                            throw IOException("Selected archive page format changed")
                        }

                        java.util.Arrays.fill(header, 0)
                        var headerBytes = 0
                        var entrySize = 0L
                        val output = if (selected) {
                            allocateOutputBuffer(page.sizeBytes.toInt()).also { pageBuffer ->
                                selectedBuffer = pageBuffer
                                require(pageBuffer.size == page.sizeBytes.toInt()) {
                                    "Selected page output buffer has an unexpected size"
                                }
                            }
                        } else {
                            null
                        }
                        var outputOffset = 0

                        while (true) {
                            val count = zip.read(buffer)
                            if (count < 0) break
                            if (count == 0) continue

                            entrySize = checkedAddWithinLimit(
                                entrySize,
                                count.toLong(),
                                limits.maxEntryBytes,
                                "An archive entry exceeds the page-size safety limit"
                            )
                            totalUncompressedBytes = checkedAddWithinLimit(
                                totalUncompressedBytes,
                                count.toLong(),
                                limits.maxTotalUncompressedBytes,
                                "Archive expands beyond the total uncompressed-size limit"
                            )

                            if (headerBytes < header.size) {
                                val copyCount = minOf(count, header.size - headerBytes)
                                System.arraycopy(buffer, 0, header, headerBytes, copyCount)
                                headerBytes += copyCount
                            }
                            if (output != null) {
                                if (outputOffset > output.size - count) {
                                    throw IOException("Selected archive page size changed")
                                }
                                System.arraycopy(buffer, 0, output, outputOffset, count)
                                outputOffset += count
                                onPageBytesCopied(output, outputOffset)
                            }
                        }
                        zip.closeEntry()

                        if (format != null && hasSignature(format, header, headerBytes)) {
                            pageCount++
                            if (pageCount > limits.maxPages) {
                                throw ComicArchiveLimitExceededException("Archive contains too many comic pages")
                            }
                        }

                        if (selected) {
                            val pageOutput = output
                                ?: throw IOException("Selected archive page could not be read")
                            if (entrySize != page.sizeBytes || outputOffset != pageOutput.size) {
                                throw IOException("Selected archive page size changed")
                            }
                            if (format == null || !hasSignature(format, header, headerBytes)) {
                                throw IOException("Selected archive entry is not a supported image")
                            }
                            selectedBytes = pageOutput
                        }
                    }
                }
                // Validate the complete source length after the ZIP stream ends.
                drainRemainingBytes(boundedInput) { size -> ByteArray(size) }
            }

            val result = selectedBytes
                ?: throw IOException("Selected comic page was not found in the archive")
            // Transfer ownership only after the entire archive has passed validation.
            selectedBufferTransferred = true
            return result
        } finally {
            // Inflated page chunks and signature bytes are transient too.
            buffer.fill(0)
            header.fill(0)
            if (!selectedBufferTransferred) {
                selectedBuffer?.fill(0)
            }
        }
    }

    private fun drainRemainingBytes(
        input: InputStream,
        allocateScratchBuffer: (Int) -> ByteArray
    ) {
        val buffer = allocateScratchBuffer(BUFFER_SIZE)
        try {
            require(buffer.size == BUFFER_SIZE) { "Archive drain buffer has an unexpected size" }
            while (true) {
                val count = input.read(buffer)
                if (count < 0) return
                if (count == 0) continue
            }
        } finally {
            buffer.fill(0)
        }
    }

    private class NonClosingInputStream(input: InputStream) : FilterInputStream(input) {
        override fun close() = Unit
    }

    private fun formatForName(entryName: String): ComicArchiveImageFormat? {
        val fileName = entryName.replace('\\', '/').substringAfterLast('/')
        return when (fileName.substringAfterLast('.', "").lowercase(Locale.ROOT)) {
            "jpg", "jpeg" -> ComicArchiveImageFormat.JPEG
            "png" -> ComicArchiveImageFormat.PNG
            "webp" -> ComicArchiveImageFormat.WEBP
            else -> null
        }
    }

    private fun hasSignature(
        format: ComicArchiveImageFormat,
        header: ByteArray,
        length: Int
    ): Boolean = when (format) {
        ComicArchiveImageFormat.JPEG ->
            length >= 3 &&
                header[0] == 0xFF.toByte() &&
                header[1] == 0xD8.toByte() &&
                header[2] == 0xFF.toByte()

        ComicArchiveImageFormat.PNG ->
            length >= 8 &&
                header[0] == 0x89.toByte() &&
                header[1] == 0x50.toByte() &&
                header[2] == 0x4E.toByte() &&
                header[3] == 0x47.toByte() &&
                header[4] == 0x0D.toByte() &&
                header[5] == 0x0A.toByte() &&
                header[6] == 0x1A.toByte() &&
                header[7] == 0x0A.toByte()

        ComicArchiveImageFormat.WEBP ->
            length >= 12 &&
                header.copyOfRange(0, 4).contentEquals(byteArrayOf(0x52, 0x49, 0x46, 0x46)) &&
                header.copyOfRange(8, 12).contentEquals(byteArrayOf(0x57, 0x45, 0x42, 0x50))
    }

    private fun safeDisplayName(entryName: String): String {
        val baseName = entryName.replace('\\', '/').substringAfterLast('/')
        val visibleName = baseName.filter { character ->
            character >= ' ' && character != '\u007F'
        }.take(MAX_DISPLAY_NAME_CHARACTERS)
        return visibleName.ifBlank { "Comic page" }
    }

    private fun checkedAddWithinLimit(
        current: Long,
        amount: Long,
        limit: Long,
        message: String
    ): Long {
        if (amount < 0L || current > limit - amount) {
            throw ComicArchiveLimitExceededException(message)
        }
        return current + amount
    }

    private class MaxBytesInputStream(
        input: InputStream,
        private val maxBytes: Long
    ) : FilterInputStream(input) {
        private var bytesRead = 0L

        override fun read(): Int {
            val value = super.read()
            if (value >= 0) recordBytes(1L)
            return value
        }

        override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
            if (length == 0) return 0
            val remaining = maxBytes - bytesRead
            val allowedLength = if (remaining < length.toLong()) {
                (remaining + 1L).toInt().coerceAtLeast(1)
            } else {
                length
            }
            val count = super.read(buffer, offset, allowedLength)
            if (count > 0) recordBytes(count.toLong())
            return count
        }

        private fun recordBytes(count: Long) {
            if (bytesRead > maxBytes - count) {
                throw ComicArchiveLimitExceededException("Archive exceeds the compressed-size safety limit")
            }
            bytesRead += count
        }
    }

    private const val BUFFER_SIZE = 8 * 1024
    private const val MAX_DISPLAY_NAME_CHARACTERS = 160
}
