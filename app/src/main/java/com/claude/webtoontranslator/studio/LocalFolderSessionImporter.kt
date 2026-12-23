package com.claude.webtoontranslator.studio

import android.content.Context
import android.net.Uri
import android.os.CancellationSignal
import android.os.OperationCanceledException as PlatformOperationCanceledException
import android.provider.DocumentsContract
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.InternalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.IOException

/**
 * Lists only bounded metadata from a user-selected SAF tree. The caller must
 * keep the tree URI in memory only and must not persist a URI permission.
 */
internal object LocalFolderSessionImporter {
    const val MAX_CHILD_ENTRIES = 500

    suspend fun rootLocation(context: Context, treeUri: Uri): LocalFolderLocation =
        withContext(Dispatchers.IO) {
            val rootId = DocumentsContract.getTreeDocumentId(treeUri)
            val rootUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, rootId)
            val displayName = queryCancellable(
                context = context,
                uri = rootUri,
                projection = arrayOf(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val index = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
                    if (index >= 0) cursor.getString(index) else null
                } else {
                    null
                }
            } ?: throw IOException("Selected folder could not be read")
            LocalFolderLocation(rootId, displayName.ifBlank { "Selected folder" })
        }

    suspend fun listChildren(
        context: Context,
        treeUri: Uri,
        parentDocumentId: String
    ): LocalFolderListing = withContext(Dispatchers.IO) {
        val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(
            treeUri,
            parentDocumentId
        )
        val columns = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            DocumentsContract.Document.COLUMN_MIME_TYPE,
            DocumentsContract.Document.COLUMN_SIZE
        )
        val entries = mutableListOf<LocalFolderEntry>()
        var isTruncated = false
        val cursor = queryCancellable(
            context = context,
            uri = childrenUri,
            projection = columns
        ) ?: throw IOException("Folder contents could not be listed")
        cursor.use {
            val idColumn = it.getColumnIndex(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
            val nameColumn = it.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
            val mimeColumn = it.getColumnIndex(DocumentsContract.Document.COLUMN_MIME_TYPE)
            val sizeColumn = it.getColumnIndex(DocumentsContract.Document.COLUMN_SIZE)
            if (idColumn < 0 || nameColumn < 0 || mimeColumn < 0) {
                throw IOException("Folder provider returned incomplete document metadata")
            }
            var childCount = 0
            while (it.moveToNext()) {
                currentCoroutineContext().ensureActive()
                childCount++
                if (childCount > MAX_CHILD_ENTRIES) {
                    isTruncated = true
                    break
                }
                val documentId = it.getString(idColumn)?.takeIf(String::isNotBlank) ?: continue
                val displayName = it.getString(nameColumn)?.takeIf(String::isNotBlank)
                    ?: "Untitled item"
                val mimeType = if (it.isNull(mimeColumn)) null else it.getString(mimeColumn)
                val isDirectory = mimeType == DocumentsContract.Document.MIME_TYPE_DIR
                if (!LocalFolderEntryPolicy.include(displayName, mimeType, isDirectory)) continue
                val size = if (sizeColumn >= 0 && !it.isNull(sizeColumn)) {
                    it.getLong(sizeColumn).takeIf { value -> value >= 0L }
                } else {
                    null
                }
                entries += LocalFolderEntry(
                    documentId = documentId,
                    displayName = displayName,
                    mimeType = mimeType,
                    sizeBytes = size,
                    isDirectory = isDirectory
                )
            }
        }
        LocalFolderListing(
            entries = LocalFolderEntryPolicy.sort(entries),
            isTruncated = isTruncated
        )
    }


    /**
     * Propagates coroutine cancellation into the SAF provider query. Some
     * providers perform remote or removable-volume I/O while enumerating a
     * folder; cancelling the studio must not leave that query running.
     */
    @OptIn(InternalCoroutinesApi::class)
    private suspend fun queryCancellable(
        context: Context,
        uri: Uri,
        projection: Array<String>
    ) = withContext(Dispatchers.IO) {
        val signal = CancellationSignal()
        val job = currentCoroutineContext()[Job]
        val cancellationHandle = job?.invokeOnCompletion(
            onCancelling = true,
            invokeImmediately = true
        ) { cause ->
            if (cause is CancellationException) signal.cancel()
        }
        try {
            currentCoroutineContext().ensureActive()
            try {
                context.contentResolver.query(
                    uri,
                    projection,
                    null,
                    null,
                    null,
                    signal
                )
            } catch (providerCancelled: PlatformOperationCanceledException) {
                // Binder can surface CancellationSignal cancellation as Android's
                // unchecked exception before withContext observes the cancelled Job.
                // Preserve structured cancellation instead of failing the parent scope.
                currentCoroutineContext().ensureActive()
                throw IOException("Folder provider cancelled the query", providerCancelled)
            }
        } finally {
            cancellationHandle?.dispose()
        }
    }

    fun documentUri(treeUri: Uri, entry: LocalFolderEntry): Uri =
        DocumentsContract.buildDocumentUriUsingTree(treeUri, entry.documentId)
}

