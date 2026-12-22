package com.claude.webtoontranslator.studio

import android.net.Uri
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
        FakeSafDocumentsProvider.reset()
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
        FakeSafDocumentsProvider.mode = FakeSafDocumentsProvider.Mode.NULL_CURSOR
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
        FakeSafDocumentsProvider.mode = FakeSafDocumentsProvider.Mode.THROW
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

        FakeSafDocumentsProvider.mode = FakeSafDocumentsProvider.Mode.MISSING_REQUIRED_COLUMNS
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
        FakeSafDocumentsProvider.rows = rows(500)
        val accepted = runBlocking {
            LocalFolderSessionImporter.listChildren(
                context,
                treeUri,
                FakeSafDocumentsProvider.ROOT_ID
            )
        }
        assertEquals(500, accepted.size)

        FakeSafDocumentsProvider.rows = rows(501)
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
        FakeSafDocumentsProvider.rows = listOf(
            FakeSafDocumentsProvider.Row("nested/page1", "page1.jpg", "image/jpeg", 12L)
        )
        val parentId = "nested/Chapter 2"

        val result = LocalFolderSessionImporter.listChildren(context, treeUri, parentId)

        assertEquals("page1.jpg", result.single().displayName)
        assertEquals(
            DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, parentId),
            FakeSafDocumentsProvider.lastQueryUri
        )
        assertNoPersistedGrant()
    }

    @Test
    fun cancellingFolderEnumerationCancelsTheProviderQuery() = runBlocking {
        FakeSafDocumentsProvider.mode = FakeSafDocumentsProvider.Mode.BLOCK_UNTIL_CANCELLED
        val query = async(Dispatchers.IO) {
            LocalFolderSessionImporter.listChildren(
                context,
                treeUri,
                FakeSafDocumentsProvider.ROOT_ID
            )
        }
        val started = withContext(Dispatchers.IO) {
            FakeSafDocumentsProvider.queryStarted.await(5, TimeUnit.SECONDS)
        }
        assertTrue("Provider query did not start", started)

        query.cancelAndJoin()

        val observed = withContext(Dispatchers.IO) {
            FakeSafDocumentsProvider.cancellationObserved.await(5, TimeUnit.SECONDS)
        }
        assertTrue("Provider did not observe CancellationSignal.cancel()", observed)
        assertTrue(query.isCancelled)
        assertNoPersistedGrant()
    }

    private fun rows(count: Int) = (0 until count).map { index ->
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
