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
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.cancel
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
    private val archiveUri = Uri.parse(
        "content://com.claude.webtoontranslator.saf-test/archive"
    )

    @Before
    @After
    fun clearProviderFixtureBytes() {
        context.contentResolver.call(archiveUri, "reset", null, null)
    }

    @Test
    fun decodesSelectedArchivePageAndTransfersBitmapOwnership() = runBlocking {
        configureArchive(createArchive(pngFixture()))
        val indexed = ComicArchiveSessionImporter.index(context, archiveUri)
        assertEquals("fixture.cbz", indexed.displayName)
        assertEquals(1, indexed.index.pages.size)

        var registered: Bitmap? = null
        val decoded = ComicArchiveSessionImporter.decodePage(
            context = context,
            uri = archiveUri,
            page = indexed.index.pages.single(),
            onDecoded = { registered = it }
        )

        try {
            assertNotNull(registered)
            assertSame(registered, decoded)
            assertFalse(decoded.isRecycled)
            assertEquals(40, decoded.width)
            assertEquals(20, decoded.height)
            assertEquals(Color.MAGENTA, decoded.getPixel(8, 8))
        } finally {
            decoded.recycle()
        }
    }

    @Test
    fun undecodableSelectedPageDoesNotTransferBitmapOwnership() = runBlocking {
        val invalidPng = byteArrayOf(
            0x89.toByte(), 0x50, 0x4E, 0x47,
            0x0D, 0x0A, 0x1A, 0x0A
        ) + ByteArray(16) { it.toByte() }
        configureArchive(createArchive(invalidPng))
        val indexed = ComicArchiveSessionImporter.index(context, archiveUri)
        var callbackInvoked = false

        try {
            ComicArchiveSessionImporter.decodePage(
                context = context,
                uri = archiveUri,
                page = indexed.index.pages.single(),
                onDecoded = { callbackInvoked = true }
            )
            throw AssertionError("Expected the malformed PNG page to be rejected")
        } catch (_: IllegalArgumentException) {
            assertFalse(callbackInvoked)
        }
    }

    @Test
    fun cancellationAfterBitmapRegistrationLeavesUndeliveredBitmapWithOwner() {
        configureArchive(createArchive(pngFixture()))
        val indexed = runBlocking {
            ComicArchiveSessionImporter.index(context, archiveUri)
        }
        val callbackEntered = CountDownLatch(1)
        val releaseCallback = CountDownLatch(1)
        val pendingBitmap = AtomicReference<Bitmap?>(null)
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

        val decode = scope.async {
            ComicArchiveSessionImporter.decodePage(
                context = context,
                uri = archiveUri,
                page = indexed.index.pages.single(),
                onDecoded = { bitmap ->
                    pendingBitmap.set(bitmap)
                    callbackEntered.countDown()
                    check(releaseCallback.await(5, TimeUnit.SECONDS)) {
                        "Test did not release the bitmap owner callback"
                    }
                }
            )
        }

        try {
            assertTrue(
                "Archive page decode did not register bitmap ownership",
                callbackEntered.await(5, TimeUnit.SECONDS)
            )
            val registered = pendingBitmap.get()
            assertNotNull(registered)

            // The callback owns the bitmap before withContext delivers it to this caller.
            decode.cancel()
            releaseCallback.countDown()
            try {
                runBlocking { decode.await() }
                throw AssertionError("Expected cancellation at the dispatcher boundary")
            } catch (_: CancellationException) {
                // The pending owner below is responsible for retiring the undelivered bitmap.
            }

            assertTrue(
                "The registered bitmap was not retired by its pending owner",
                registered!!.isRecycled
            )
        } finally {
            releaseCallback.countDown()
            pendingBitmap.get()?.let { if (!it.isRecycled) it.recycle() }
            scope.cancel()
        }
    }

    private fun configureArchive(bytes: ByteArray) {
        val extras = Bundle().apply { putByteArray("archive_bytes", bytes) }
        context.contentResolver.call(archiveUri, "configure_archive", null, extras)
        bytes.fill(0)
    }

    private fun createArchive(pageBytes: ByteArray): ByteArray =
        ByteArrayOutputStream().use { output ->
            ZipOutputStream(output).use { zip ->
                zip.putNextEntry(ZipEntry("001.png"))
                zip.write(pageBytes)
                zip.closeEntry()
            }
            output.toByteArray()
        }.also { pageBytes.fill(0) }

    private fun pngFixture(): ByteArray {
        val bitmap = Bitmap.createBitmap(40, 20, Bitmap.Config.ARGB_8888).apply {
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
}
