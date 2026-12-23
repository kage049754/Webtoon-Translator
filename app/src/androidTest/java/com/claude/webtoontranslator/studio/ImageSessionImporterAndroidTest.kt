package com.claude.webtoontranslator.studio

import android.graphics.Bitmap
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import androidx.exifinterface.media.ExifInterface
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.claude.webtoontranslator.util.InFlightResourceRetainer
import java.io.ByteArrayOutputStream
import java.util.concurrent.atomic.AtomicReference
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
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
class ImageSessionImporterAndroidTest {
    private val context get() = InstrumentationRegistry.getInstrumentation().context
    private val imageUri = Uri.parse("content://com.claude.webtoontranslator.image-test/fixture")

    @Before
    fun resetFixture() {
        resetProvider()
    }

    @After
    fun clearFixture() {
        resetProvider()
    }

    @Test
    fun decodeTransfersTheSameLiveBitmapToTheRegisteredOwner() = runBlocking {
        configureImage(pngFixture(), "image/png")
        val registered = AtomicReference<Bitmap?>()

        val decoded = ImageSessionImporter.decode(
            context = context,
            uri = imageUri,
            onDecoded = registered::set
        )

        try {
            assertSame(decoded, registered.get())
            assertFalse(decoded.isRecycled)
            assertEquals(96, decoded.width)
            assertEquals(48, decoded.height)
            assertEquals(Color.MAGENTA, decoded.getPixel(12, 12))
            assertNoPersistedGrant()
        } finally {
            if (!decoded.isRecycled) decoded.recycle()
        }
    }

    @Test
    fun absentExifMetadataFallsBackToNormalOrientation() = runBlocking {
        configureImage(pngFixture(), "image/png")

        val decoded = ImageSessionImporter.decode(
            context = context,
            uri = imageUri,
            onDecoded = {}
        )

        try {
            assertEquals(96, decoded.width)
            assertEquals(48, decoded.height)
            assertFalse(decoded.isRecycled)
        } finally {
            if (!decoded.isRecycled) decoded.recycle()
        }
    }

    @Test
    fun validExifRotationIsAppliedToTheDecodedBitmap() = runBlocking {
        configureImage(jpegWithOrientation(ExifInterface.ORIENTATION_ROTATE_90), "image/jpeg")

        val decoded = ImageSessionImporter.decode(
            context = context,
            uri = imageUri,
            onDecoded = {}
        )

        try {
            assertEquals(48, decoded.width)
            assertEquals(96, decoded.height)
            assertFalse(decoded.isRecycled)
        } finally {
            if (!decoded.isRecycled) decoded.recycle()
        }
    }

    @Test
    fun callbackFailureRecyclesTheBitmapBeforePropagating() = runBlocking {
        configureImage(pngFixture(), "image/png")
        val delivered = AtomicReference<Bitmap?>()
        val failure = runCatching {
            ImageSessionImporter.decode(
                context = context,
                uri = imageUri,
                onDecoded = { bitmap ->
                    delivered.set(bitmap)
                    throw IllegalStateException("simulated owner registration failure")
                }
            )
        }.exceptionOrNull()

        assertTrue(failure is IllegalStateException)
        assertEquals("simulated owner registration failure", failure?.message)
        assertNotNull(delivered.get())
        assertTrue(delivered.get()!!.isRecycled)
    }

    @Test
    fun cancellationAtDispatcherReturnBoundaryLeavesRegisteredBitmapForOwnerCleanup() = runBlocking {
        configureImage(pngFixture(), "image/png")
        val parent = Job()
        val pending = AtomicReference<Bitmap?>()
        val owner = InFlightResourceRetainer<Bitmap>(
            rememberClosedResources = false,
            closeResource = { bitmap ->
                if (!bitmap.isRecycled) bitmap.recycle()
            }
        )
        val scope = CoroutineScope(parent + Dispatchers.Default)
        val import = scope.async {
            ImageSessionImporter.decode(
                context = context,
                uri = imageUri,
                onDecoded = { bitmap ->
                    owner.acquire(bitmap)
                    pending.set(bitmap)
                    parent.cancel(CancellationException("cancel after ownership registration"))
                }
            )
        }

        val failure = runCatching { import.await() }.exceptionOrNull()
        assertTrue("The dispatcher return boundary must report cancellation", failure is CancellationException)
        assertTrue(parent.isCancelled)
        val registered = pending.get()
        assertNotNull("The callback must register ownership before the boundary", registered)
        assertFalse("Ownership transfer means the importer must not recycle it prematurely", registered!!.isRecycled)

        // Mirrors discardPendingImport(): retire and release the pending owner's lease.
        owner.retire(registered)
        owner.release(registered)
        assertTrue("The pending owner must recycle an undelivered bitmap", registered.isRecycled)
    }

    private fun configureImage(encoded: ByteArray, mimeType: String) {
        try {
            context.contentResolver.call(
                imageUri,
                "configure",
                mimeType,
                Bundle().apply { putByteArray("encoded", encoded) }
            )
        } finally {
            encoded.fill(0)
        }
    }

    private fun resetProvider() {
        context.contentResolver.call(imageUri, "reset", null, null)
    }

    private fun assertNoPersistedGrant() {
        assertFalse(
            context.contentResolver.persistedUriPermissions.any {
                it.uri.authority == FakeImageContentProvider.AUTHORITY
            }
        )
    }

    private fun pngFixture(): ByteArray = encodeBitmap(Bitmap.CompressFormat.PNG, null)

    private fun jpegWithOrientation(orientation: Int): ByteArray {
        val jpeg = encodeBitmap(Bitmap.CompressFormat.JPEG, 100)
        val tiff = byteArrayOf(
            0x49, 0x49, 0x2A, 0x00,
            0x08, 0x00, 0x00, 0x00,
            0x01, 0x00,
            0x12, 0x01,
            0x03, 0x00,
            0x01, 0x00, 0x00, 0x00,
            orientation.toByte(), 0x00, 0x00, 0x00,
            0x00, 0x00, 0x00, 0x00
        )
        val payload = "Exif\u0000\u0000".toByteArray(Charsets.US_ASCII) + tiff
        val segmentLength = payload.size + 2
        val app1 = byteArrayOf(
            0xFF.toByte(),
            0xE1.toByte(),
            (segmentLength shr 8).toByte(),
            segmentLength.toByte()
        ) + payload
        return try {
            jpeg.copyOfRange(0, 2) + app1 + jpeg.copyOfRange(2, jpeg.size)
        } finally {
            jpeg.fill(0)
        }
    }

    private fun encodeBitmap(format: Bitmap.CompressFormat, quality: Int?): ByteArray {
        val source = Bitmap.createBitmap(96, 48, Bitmap.Config.ARGB_8888).apply {
            eraseColor(Color.MAGENTA)
        }
        return try {
            ByteArrayOutputStream().use { output ->
                source.compress(format, quality ?: 100, output)
                output.toByteArray()
            }
        } finally {
            source.recycle()
        }
    }
}
