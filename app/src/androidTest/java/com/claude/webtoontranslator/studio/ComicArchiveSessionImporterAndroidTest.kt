package com.claude.webtoontranslator.studio

import android.graphics.Bitmap
import android.graphics.BitmapFactory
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
import org.junit.Before
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ComicArchiveSessionImporterAndroidTest {
    private val context get() = InstrumentationRegistry.getInstrumentation().context
    private val archiveUri = Uri.parse(
        "content://com.claude.webtoontranslator.saf-test/archive"
    )

    @Before
    @After
    fun clearArchiveFixtureBytes() {
        context.contentResolver.call(archiveUri, "reset", null, null)
    }

    @Test
    fun successfulPageDecodeClearsEncodedBytesAfterOwnershipTransfer() = runBlocking {
        configureArchive()
        val page = ComicArchiveSessionImporter.index(context, archiveUri).index.pages.single()
        val encoded = AtomicReference<ByteArray?>(null)
        var registered: Bitmap? = null

        val decoded = ComicArchiveSessionImporter.decodePage(
            context = context,
            uri = archiveUri,
            page = page,
            onDecoded = { registered = it },
            onEncodedBytesRead = { encoded.set(it) }
        )

        try {
            assertSame(registered, decoded)
            assertFalse(decoded.isRecycled)
            assertEquals(32, decoded.width)
            assertEquals(16, decoded.height)
            assertEncodedBytesCleared(encoded.get())
        } finally {
            decoded.recycle()
        }
    }

    @Test
    fun decodeFailureClearsEncodedBytesAndRecyclesAnyCreatedBitmap() = runBlocking {
        configureArchive()
        val page = ComicArchiveSessionImporter.index(context, archiveUri).index.pages.single()
        val encoded = AtomicReference<ByteArray?>(null)
        val registered = AtomicReference<Bitmap?>(null)

        try {
            ComicArchiveSessionImporter.decodePage(
                context = context,
                uri = archiveUri,
                page = page,
                onDecoded = { bitmap ->
                    registered.set(bitmap)
                    throw IllegalStateException("simulated archive owner failure")
                },
                onEncodedBytesRead = { encoded.set(it) }
            )
            throw AssertionError("Expected owner callback failure")
        } catch (failure: IllegalStateException) {
            assertEquals("simulated archive owner failure", failure.message)
        }

        assertNotNull(registered.get())
        assertTrue(registered.get()!!.isRecycled)
        assertEncodedBytesCleared(encoded.get())
    }

    @Test
    fun cancellationBeforeBitmapDecodeClearsTheReadPageBytes() = runBlocking {
        configureArchive()
        val page = ComicArchiveSessionImporter.index(context, archiveUri).index.pages.single()
        val encoded = AtomicReference<ByteArray?>(null)
        val callbackEntered = CountDownLatch(1)
        val releaseCallback = CountDownLatch(1)
        val decoded = AtomicReference<Bitmap?>(null)

        val load = async(Dispatchers.Default) {
            ComicArchiveSessionImporter.decodePage(
                context = context,
                uri = archiveUri,
                page = page,
                onDecoded = { decoded.set(it) },
                onEncodedBytesRead = { bytes ->
                    encoded.set(bytes)
                    callbackEntered.countDown()
                    check(releaseCallback.await(5, TimeUnit.SECONDS)) {
                        "Test did not release the encoded-byte callback"
                    }
                }
            )
        }

        assertTrue("Encoded page bytes were not observed", callbackEntered.await(5, TimeUnit.SECONDS))
        load.cancel()
        releaseCallback.countDown()
        try {
            load.await()
            throw AssertionError("Expected cancellation before bitmap decode")
        } catch (_: CancellationException) {
            // Cancellation is expected after the encoded buffer has been observed.
        }

        assertEquals(null, decoded.get())
        assertEncodedBytesCleared(encoded.get())
    }

    @Test
    fun cancellationAfterBitmapDecodeLetsPendingOwnerRetireBitmapAndClearsEncodedBytes() = runBlocking {
        configureArchive()
        val page = ComicArchiveSessionImporter.index(context, archiveUri).index.pages.single()
        val encoded = AtomicReference<ByteArray?>(null)
        val pendingBitmap = AtomicReference<Bitmap?>(null)
        val callbackEntered = CountDownLatch(1)
        val releaseCallback = CountDownLatch(1)

        val load = async(Dispatchers.Default) {
            ComicArchiveSessionImporter.decodePage(
                context = context,
                uri = archiveUri,
                page = page,
                onDecoded = { bitmap ->
                    pendingBitmap.set(bitmap)
                    callbackEntered.countDown()
                    check(releaseCallback.await(5, TimeUnit.SECONDS)) {
                        "Test did not release the bitmap ownership callback"
                    }
                },
                onEncodedBytesRead = { encoded.set(it) }
            )
        }

        assertTrue("Decoded bitmap was not registered", callbackEntered.await(5, TimeUnit.SECONDS))
        val registered = pendingBitmap.get()
        assertNotNull(registered)
        load.cancel()
        releaseCallback.countDown()
        try {
            load.await()
            throw AssertionError("Expected cancellation at dispatcher return")
        } catch (_: CancellationException) {
            // Mirrors the studio's discardPendingImport cleanup for undelivered bitmaps.
        } finally {
            pendingBitmap.get()?.let { if (!it.isRecycled) it.recycle() }
        }

        assertTrue(registered!!.isRecycled)
        assertEncodedBytesCleared(encoded.get())
    }

    private fun configureArchive() {
        val png = pngFixture()
        val archive = ByteArrayOutputStream().use { output ->
            ZipOutputStream(output).use { zip ->
                zip.putNextEntry(ZipEntry("chapter/page-01.png"))
                zip.write(png)
                zip.closeEntry()
            }
            output.toByteArray()
        }
        val extras = Bundle().apply { putByteArray("archive_bytes", archive) }
        context.contentResolver.call(
            archiveUri,
            "configure_archive",
            "application/vnd.comicbook+zip",
            extras
        )
        png.fill(0)
        archive.fill(0)
    }

    private fun pngFixture(): ByteArray {
        val bitmap = Bitmap.createBitmap(32, 16, Bitmap.Config.ARGB_8888).apply {
            eraseColor(Color.MAGENTA)
        }
        return try {
            ByteArrayOutputStream().use { output ->
                check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, output))
                output.toByteArray()
            }
        } finally {
            bitmap.recycle()
        }
    }

    private fun assertEncodedBytesCleared(bytes: ByteArray?) {
        assertNotNull("Encoded page byte reference was not captured", bytes)
        assertTrue("Encoded page byte array retained content", bytes!!.all { it == 0.toByte() })
    }
}
