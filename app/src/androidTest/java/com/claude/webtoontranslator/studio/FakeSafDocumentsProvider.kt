package com.claude.webtoontranslator.studio

import android.content.ContentProvider
import android.content.ContentValues
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import android.os.Bundle
import android.os.CancellationSignal
import android.os.OperationCanceledException
import android.provider.DocumentsContract
import java.util.concurrent.CountDownLatch

/** Test-only provider used to exercise real ContentResolver/SAF URI behavior. */
class FakeSafDocumentsProvider : ContentProvider() {
    override fun onCreate(): Boolean = true

    override fun query(
        uri: Uri,
        projection: Array<out String>?,
        queryArgs: Bundle?,
        cancellationSignal: CancellationSignal?
    ): Cursor? = respond(uri, projection, cancellationSignal)

    @Suppress("DEPRECATION")
    override fun query(
        uri: Uri,
        projection: Array<out String>?,
        selection: String?,
        selectionArgs: Array<out String>?,
        sortOrder: String?
    ): Cursor? = respond(uri, projection, null)

    private fun respond(
        uri: Uri,
        projection: Array<out String>?,
        cancellationSignal: CancellationSignal?
    ): Cursor? {
        lastQueryUri = uri
        if (mode == Mode.NULL_CURSOR) return null
        if (uri.lastPathSegment == "children") {
            when (mode) {
                Mode.THROW -> throw IllegalStateException("simulated SAF provider failure")
                Mode.NULL_CURSOR -> return null
                Mode.MISSING_REQUIRED_COLUMNS -> {
                    return MatrixCursor(
                        arrayOf(
                            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                            DocumentsContract.Document.COLUMN_MIME_TYPE,
                            DocumentsContract.Document.COLUMN_SIZE
                        )
                    )
                }
                Mode.BLOCK_UNTIL_CANCELLED -> {
                    queryStarted.countDown()
                    val signal = checkNotNull(cancellationSignal) {
                        "ContentResolver did not forward the cancellation signal"
                    }
                    val deadline = System.nanoTime() + java.util.concurrent.TimeUnit.SECONDS.toNanos(5)
                    while (!signal.isCanceled && System.nanoTime() < deadline) {
                        Thread.sleep(5)
                    }
                    if (!signal.isCanceled) {
                        throw AssertionError("CancellationSignal was not forwarded to the provider")
                    }
                    cancellationObserved.countDown()
                    signal.throwIfCanceled()
                    throw OperationCanceledException("Expected cancellation")
                }
                Mode.NORMAL -> Unit
                else -> throw IllegalStateException("Unknown SAF test provider mode: $mode")
            }
            val columns = projection?.map { it }?.toTypedArray() ?: CHILD_COLUMNS
            return MatrixCursor(columns).apply {
                rows.forEach { row ->
                    addRow(columns.map { column ->
                        when (column) {
                            DocumentsContract.Document.COLUMN_DOCUMENT_ID -> row.documentId
                            DocumentsContract.Document.COLUMN_DISPLAY_NAME -> row.displayName
                            DocumentsContract.Document.COLUMN_MIME_TYPE -> row.mimeType
                            DocumentsContract.Document.COLUMN_SIZE -> row.sizeBytes
                            else -> null
                        }
                    }.toTypedArray())
                }
            }
        }

        val columns = projection?.map { it }?.toTypedArray()
            ?: arrayOf(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
        return MatrixCursor(columns).apply {
            addRow(columns.map { column ->
                if (column == DocumentsContract.Document.COLUMN_DISPLAY_NAME) ROOT_NAME else null
            }.toTypedArray())
        }
    }

    override fun call(method: String, arg: String?, extras: Bundle?): Bundle? {
        return when (method) {
            "reset" -> {
                resetState()
                Bundle()
            }
            "configure" -> {
                mode = when (arg) {
                    null, Mode.NORMAL -> Mode.NORMAL
                    Mode.NULL_CURSOR -> Mode.NULL_CURSOR
                    Mode.THROW -> Mode.THROW
                    Mode.MISSING_REQUIRED_COLUMNS -> Mode.MISSING_REQUIRED_COLUMNS
                    Mode.BLOCK_UNTIL_CANCELLED -> Mode.BLOCK_UNTIL_CANCELLED
                    else -> throw IllegalArgumentException("Unknown SAF test provider mode: $arg")
                }
                val ids = extras?.getStringArrayList("ids").orEmpty()
                val names = extras?.getStringArrayList("names").orEmpty()
                val mimes = extras?.getStringArrayList("mimes").orEmpty()
                val sizes = extras?.getLongArray("sizes")
                rows = ids.indices.map { index ->
                    Row(
                        documentId = ids[index],
                        displayName = names.getOrNull(index) ?: "Untitled item",
                        mimeType = mimes.getOrNull(index)?.ifBlank { null },
                        sizeBytes = sizes?.getOrNull(index)
                    )
                }
                Bundle()
            }
            "await_query_started" -> awaitLatch(queryStarted, arg)
            "await_cancellation" -> awaitLatch(cancellationObserved, arg)
            "last_query_uri" -> Bundle().apply {
                putString("uri", lastQueryUri?.toString())
            }
            else -> throw IllegalArgumentException("Unknown test provider call: $method")
        }
    }

    private fun awaitLatch(latch: CountDownLatch, timeout: String?): Bundle =
        Bundle().apply {
            putBoolean(
                "ready",
                latch.await(timeout?.toLongOrNull() ?: 5_000L, java.util.concurrent.TimeUnit.MILLISECONDS)
            )
        }

    override fun getType(uri: Uri): String = "vnd.android.document/directory"
    override fun insert(uri: Uri, values: ContentValues?): Uri? =
        throw UnsupportedOperationException("Read-only test provider")
    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?): Int =
        throw UnsupportedOperationException("Read-only test provider")
    override fun update(
        uri: Uri,
        values: ContentValues?,
        selection: String?,
        selectionArgs: Array<out String>?
    ): Int = throw UnsupportedOperationException("Read-only test provider")

    data class Row(
        val documentId: String,
        val displayName: String,
        val mimeType: String?,
        val sizeBytes: Long?
    )

    object Mode {
        const val NORMAL = "NORMAL"
        const val NULL_CURSOR = "NULL_CURSOR"
        const val THROW = "THROW"
        const val MISSING_REQUIRED_COLUMNS = "MISSING_REQUIRED_COLUMNS"
        const val BLOCK_UNTIL_CANCELLED = "BLOCK_UNTIL_CANCELLED"
    }

    companion object {
        const val AUTHORITY = "com.claude.webtoontranslator.saf-test"
        const val ROOT_ID = "root"
        const val ROOT_NAME = "Fixture folder"
        private val CHILD_COLUMNS = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            DocumentsContract.Document.COLUMN_MIME_TYPE,
            DocumentsContract.Document.COLUMN_SIZE
        )

        @Volatile var mode: String = Mode.NORMAL
        @Volatile var rows: List<Row> = emptyList()
        @Volatile var lastQueryUri: Uri? = null
        @Volatile var queryStarted = CountDownLatch(1)
        @Volatile var cancellationObserved = CountDownLatch(1)

        private fun resetState() {
            mode = Mode.NORMAL
            rows = emptyList()
            lastQueryUri = null
            queryStarted = CountDownLatch(1)
            cancellationObserved = CountDownLatch(1)
        }
    }
}
