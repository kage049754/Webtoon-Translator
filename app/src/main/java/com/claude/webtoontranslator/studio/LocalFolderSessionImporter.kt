package com.claude.webtoontranslator.studio

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import kotlinx.coroutines.Dispatchers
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
            val displayName = context.contentResolver.query(
                rootUri,
                arrayOf(DocumentsContract.Document.COLUMN_DISPLAY_NAME),
                null,
                null,
                null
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
    ): List<LocalFolderEntry> = withContext(Dispatchers.IO) {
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
        val resolver = context.contentResolver
        val cursor = resolver.query(childrenUri, columns, null, null, null)
            ?: throw IOException("Folder contents could not be listed")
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
                    throw LocalFolderLimitExceededException(
                        "This folder contains more than $MAX_CHILD_ENTRIES entries. Open a smaller subfolder."
                    )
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
        LocalFolderEntryPolicy.sort(entries)
    }

    fun documentUri(treeUri: Uri, entry: LocalFolderEntry): Uri =
        DocumentsContract.buildDocumentUriUsingTree(treeUri, entry.documentId)
}

internal class LocalFolderLimitExceededException(message: String) : IOException(message)
