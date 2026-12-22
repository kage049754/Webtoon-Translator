package com.claude.webtoontranslator.studio

import android.net.Uri
import android.os.Bundle
import android.provider.DocumentsContract
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class LocalFolderSessionImporterAndroidTest {
    private val context get() = InstrumentationRegistry.getInstrumentation().context
    private val treeUri: Uri
        get() = DocumentsContract.buildTreeDocumentUri(
            FakeSafDocumentsProvider.AUTHORITY,
            FakeSafDocumentsProvider.ROOT_ID
        )

    @Before
    fun resetProvider() {
        context.contentResolver.call(treeUri, "reset", null, null)
    }

    @Test
    fun rootLocationReadsTheProviderDisplayNameWithoutPersistingPermission() = runBlocking {
        assertEquals(
            LocalFolderLocation(FakeSafDocumentsProvider.ROOT_ID, FakeSafDocumentsProvider.ROOT_NAME),
            LocalFolderSessionImporter.rootLocation(context, treeUri)
        )
        assertNoPersistedGrant()
    }

    @Test
    fun nullRootAndChildCursorsBecomeReadableIoFailures() {
        configure(FakeSafDocumentsProvider.Mode.NULL_CURSOR)
        assertThrowsIOException {
            runBlocking { LocalFolderSessionImporter.rootLocation(context, treeUri) }
        }
        assertThrowsIOException {
            runBlocking {
                LocalFolderSessionImporter.listChildren(
                    context,
                    treeUri,
                    FakeSafDocumentsProvider.ROOT_ID
                )
            }
        }
    }

    @Test
    fun providerExceptionsPropagateAndMissingRequiredColumnsFailSafely() {
        configure(FakeSafDocumentsProvider.Mode.THROW)
        try {
            runBlocking {
                LocalFolderSessionImporter.listChildren(
                    context,
                    treeUri,
                    FakeSafDocumentsProvider.ROOT_ID
                )
            }
            throw AssertionError("Expected provider failure")
        } catch (failure: IllegalStateException) {
            assertEquals("simulated SAF provider failure", failure.message)
        }

        configure(FakeSafDocumentsProvider.Mode.MISSING_REQUIRED_COLUMNS)
        assertThrowsIOException {
            runBlocking {
                LocalFolderSessionImporter.listChildren(
                    context,
                    treeUri,
                    FakeSafDocumentsProvider.ROOT_ID
                )
            }
        }
    }

    @Test
    fun acceptsExactlyFiveHundredEntriesAndRejectsFiveHundredAndOne() {
        configure(rows = rows(500))
        val accepted = runBlocking {
            LocalFolderSessionImporter.listChildren(
                context,
                treeUri,
                FakeSafDocumentsProvider.ROOT_ID
            )
        }
        assertEquals(500, accepted.size)

        configure(rows = rows(501))
        try {
            runBlocking {
                LocalFolderSessionImporter.listChildren(
                    context,
                    treeUri,
                    FakeSafDocumentsProvider.ROOT_ID
                )
            }
            throw AssertionError("Expected entry limit failure")
        } catch (_: LocalFolderLimitExceededException) {
            // Expected: the 501st provider entry is rejected before it is retained.
        }
    }

    @Test
    fun nestedDocumentIdsArePassedToTheProviderAndNoGrantIsPersisted() = runBlocking {
        configure(
            rows = listOf(
                FakeSafDocumentsProvider.Row("nested/page1", "page1.jpg", "image/jpeg", 12L)
            )
        )
        val parentId = "nested/Chapter 2"

        val result = LocalFolderSessionImporter.listChildren(context, treeUri, parentId)

        assertEquals("page1.jpg", result.single().displayName)
        assertEquals(
            DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, parentId),
            lastQueryUri()
        )
        assertNoPersistedGrant()
    }

    @Test
    fun cancellingFolderEnumerationCancelsTheProviderQuery() = runBlocking {
        configure(FakeSafDocumentsProvider.Mode.BLOCK_UNTIL_CANCELLED)
        val query = async(Dispatchers.IO) {
            LocalFolderSessionImporter.listChildren(
                context,
                treeUri,
                FakeSafDocumentsProvider.ROOT_ID
            )
        }
        val started = awaitProviderLatch("await_query_started")
        assertTrue("Provider query did not start", started)

        query.cancelAndJoin()

        val observed = awaitProviderLatch("await_cancellation")
        assertTrue("Provider did not observe CancellationSignal.cancel()", observed)
        assertTrue(query.isCancelled)
        assertNoPersistedGrant()
    }


    private fun configure(
        mode: FakeSafDocumentsProvider.Mode = FakeSafDocumentsProvider.Mode.NORMAL,
        rows: List<FakeSafDocumentsProvider.Row> = emptyList()
    ) {
        val extras = Bundle().apply {
            putStringArrayList("ids", ArrayList(rows.map { it.documentId }))
            putStringArrayList("names", ArrayList(rows.map { it.displayName }))
            putStringArrayList("mimes", ArrayList(rows.map { it.mimeType.orEmpty() }))
            putLongArray("sizes", rows.map { it.sizeBytes ?: -1L }.toLongArray())
        }
        context.contentResolver.call(treeUri, "configure", mode.name, extras)
    }

    private suspend fun awaitProviderLatch(method: String): Boolean {
        val result = withContext(Dispatchers.IO) {
            context.contentResolver.call(treeUri, method, "5000", null)
        }
        return result?.getBoolean("ready") == true
    }

    private fun lastQueryUri(): Uri? {
        val result = context.contentResolver.call(treeUri, "last_query_uri", null, null)
        return result?.getString("uri")?.let(Uri::parse)
    }

    private fun rows(count: Int) =  (0 until count).map { index ->
        FakeSafDocumentsProvider.Row(
            documentId = "page-$index",
            displayName = "page$index.jpg",
            mimeType = "image/jpeg",
            sizeBytes = index.toLong()
        )
    }

    private fun assertNoPersistedGrant() {
        assertFalse(
            context.contentResolver.persistedUriPermissions.any {
                it.uri.authority == FakeSafDocumentsProvider.AUTHORITY
            }
        )
    }

    private fun assertThrowsIOException(block: () -> Unit) {
        try {
            block()
            throw AssertionError("Expected IOException")
        } catch (_: IOException) {
            // Expected provider boundary failure.
        }
    }
}
