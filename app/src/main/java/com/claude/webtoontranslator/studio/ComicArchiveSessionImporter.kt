package com.claude.webtoontranslator.studio

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.provider.OpenableColumns
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.FilterInputStream
import java.io.IOException
import java.io.InputStream
import kotlin.coroutines.CoroutineContext

/**
 * Makes blocking ZIP reads cancellation-aware at each stream read boundary.
 * This lets a cancelled page load stop decompressing instead of waiting for
 * the full archive scan to finish.
 */
internal class CancellationAwareArchiveInputStream(
    input: InputStream,
    private val coroutineContext: CoroutineContext
) : FilterInputStream(input) {
    override fun read(): Int {
        coroutineContext.ensureActive()
        return super.read()
    }

    override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
        coroutineContext.ensureActive()
        return super.read(buffer, offset, length)
    }
}

/**
 * Runs an archive-page decode action while guaranteeing that the encoded page
 * is cleared whether decoding succeeds, throws, or is cancelled.
 */
internal inline fun <T> withClearedArchivePageBytes(
    encoded: ByteArray,
    action: (ByteArray) -> T
): T = try {
    action(encoded)
} finally {
    encoded.fill(0)
}

/**
 * Ephemeral archive index and page decoder; no URI grant is persisted and no entry is extracted.
 */
internal object ComicArchiveSessionImporter {
    data class IndexedArchive(
        val displayName: String,
        val index: ComicArchiveIndex
    )

    suspend fun index(context: Context, uri: Uri): IndexedArchive = withContext(Dispatchers.IO) {
        val resolver = context.contentResolver
        val displayName = queryDisplayName(context, uri)
        val mimeType = resolver.getType(uri)
        require(ComicArchiveZipReader.supportsArchive(displayName, mimeType)) {
            "Choose a supported CBZ or ZIP archive"
        }

        val coroutineContext = currentCoroutineContext()
        val archiveIndex = resolver.openInputStream(uri)?.use { input ->
            ComicArchiveZipReader.index(
                CancellationAwareArchiveInputStream(input, coroutineContext)
            )
        } ?: throw IOException("Archive could not be opened")
        if (archiveIndex.pages.isEmpty()) {
            throw IOException("Archive contains no supported image pages")
        }
        IndexedArchive(displayName, archiveIndex)
    }

    suspend fun decodePage(
        context: Context,
        uri: Uri,
        page: ComicArchivePage,
        onDecoded: (Bitmap) -> Unit
    ): Bitmap = withContext(Dispatchers.IO) {
        val resolver = context.contentResolver
        val coroutineContext = currentCoroutineContext()
        val encoded = resolver.openInputStream(uri)?.use { input ->
            ComicArchiveZipReader.readPage(
                CancellationAwareArchiveInputStream(input, coroutineContext),
                page
            )
        } ?: throw IOException("Archive page could not be opened")

        var decoded: Bitmap? = null
        try {
            withClearedArchivePageBytes(encoded) { pageBytes ->
                val bitmap = ImageSessionImporter.decodeEncodedBytes(pageBytes)
                decoded = bitmap
                currentCoroutineContext().ensureActive()
                onDecoded(bitmap)
                bitmap
            }
        } catch (cancelled: CancellationException) {
            decoded?.let { if (!it.isRecycled) it.recycle() }
            throw cancelled
        } catch (failure: OutOfMemoryError) {
            decoded?.let { if (!it.isRecycled) it.recycle() }
            throw failure
        } catch (failure: Exception) {
            decoded?.let { if (!it.isRecycled) it.recycle() }
            throw failure
        }
    }

    private fun queryDisplayName(context: Context, uri: Uri): String {
        val fromProvider = context.contentResolver.query(
            uri,
            arrayOf(OpenableColumns.DISPLAY_NAME),
            null,
            null,
            null
        )?.use { cursor ->
            val column = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (column >= 0 && cursor.moveToFirst()) cursor.getString(column) else null
        }
        return fromProvider?.takeIf(String::isNotBlank)
            ?: uri.lastPathSegment?.substringAfterLast('/')?.takeIf(String::isNotBlank)
            ?: "comic.cbz"
    }
}
