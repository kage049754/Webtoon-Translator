package com.claude.webtoontranslator.studio

import android.graphics.Bitmap
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import java.io.ByteArrayOutputStream
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ComicArchiveSessionImporterAndroidTest {
    private val context get() = InstrumentationRegistry.getInstrumentation().context
    private val archiveUri = Uri.parse("content://com.claude.webtoontranslator.saf-test/archive")

    @Before
    @After
    fun clearProviderFixtureBytes() {
        context.contentResolver.call(archiveUri, "reset", null, null)
    }

    @Test
    fun indexesAndDecodesArchivePageThroughTheSafProvider() = runBlocking {
        configureArchive(singlePageArchive())
        val indexed = ComicArchiveSessionImporter.index(context, archiveUri)
        assertEquals("fixture.cbz", indexed.displayName)
        assertEquals(1, indexed.index.pages.size)

        var registered: Bitmap? = null
        val decoded = ComicArchiveSessionImporter.decodePage(
            context, archiveUri, indexed.index.pages.single()
        ) { registered = it }

        try {
            assertNotNull(registered)
            assertSame(registered, decoded)
            assertFalse(decoded.isRecycled)
            assertEquals(48, decoded.width)
            assertEquals(24, decoded.height)
            assertEquals(Color.CYAN, decoded.getPixel(8, 8))
        } finally {
            decoded.recycle()
        }
    }

    @Test
    fun callbackFailureRecyclesArchiveBitmapBeforeReturningFailure() = runBlocking {
        configureArchive(singlePageArchive())
        val page = ComicArchiveSessionImporter.index(context, archiveUri).index.pages.single()
        var registered: Bitmap? = null
        try {
            ComicArchiveSessionImporter.decodePage(context, archiveUri, page) {
                registered = it
                throw IllegalStateException("simulated archive owner registration failure")
            }
            throw AssertionError("Expected owner registration failure")
        } catch (failure: IllegalStateException) {
            assertEquals("simulated archive owner registration failure", failure.message)
            assertNotNull(registered)
            assertTrue(registered!!.isRecycled)
        }
    }

    @Test
    fun cancellationAfterArchiveBitmapRegistrationLeavesPendingOwnerAbleToRetireIt() = runBlocking {
        configureArchive(singlePageArchive())
        val page = ComicArchiveSessionImporter.index(context, archiveUri).index.pages.single()
        val callbackEntered = CountDownLatch(1)
        val releaseCallback = CountDownLatch(1)
        val pendingBitmap = AtomicReference<Bitmap?>(null)

        val decode = async(Dispatchers.Default) {
            ComicArchiveSessionImporter.decodePage(context, archiveUri, page) { bitmap ->
                pendingBitmap.set(bitmap)
                callbackEntered.countDown()
                check(releaseCallback.await(5, TimeUnit.SECONDS)) {
                    "Test did not release the archive ownership callback"
                }
            }
        }

        assertTrue(callbackEntered.await(5, TimeUnit.SECONDS))
        val registered = pendingBitmap.get()
        assertNotNull(registered)
        decode.cancel()
        releaseCallback.countDown()
        try {
            decode.await()
            throw AssertionError("Expected dispatcher-boundary cancellation")
        } catch (_: CancellationException) {
            // Pending owner cleanup retires the bitmap that could not be delivered.
        } finally {
            pendingBitmap.get()?.let { if (!it.isRecycled) it.recycle() }
        }
        assertTrue(registered!!.isRecycled)
    }

    private fun configureArchive(bytes: ByteArray) {
        val extras = Bundle().apply {
            putByteArray("archive_bytes", bytes)
            putString("archive_mime_type", "application/vnd.comicbook+zip")
        }
        context.contentResolver.call(archiveUri, "configure_archive", "fixture.cbz", extras)
        bytes.fill(0)
    }

    private fun singlePageArchive(): ByteArray {
        val bitmap = Bitmap.createBitmap(48, 24, Bitmap.Config.ARGB_8888).apply {
            eraseColor(Color.CYAN)
        }
        val encoded = try {
            ByteArrayOutputStream().use { output ->
                check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, output))
                output.toByteArray()
            }
        } finally {
            bitmap.recycle()
        }
        return try {
            ByteArrayOutputStream().use { output ->
                ZipOutputStream(output).use { zip ->
                    zip.putNextEntry(ZipEntry("page-001.png"))
                    zip.write(encoded)
                    zip.closeEntry()
                }
                output.toByteArray()
            }
        } finally {
            encoded.fill(0)
        }
    }
}
