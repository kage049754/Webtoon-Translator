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
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ImageSessionImporterAndroidTest {
    private val context get() = InstrumentationRegistry.getInstrumentation().context
    private val imageUri = Uri.parse(
        "content://com.claude.webtoontranslator.saf-test/image"
    )

    @Before
    @After
    fun clearProviderFixtureBytes() {
        context.contentResolver.call(imageUri, "reset", null, null)
    }

    @Test
    fun successfulDecodeTransfersTheSameLiveBitmapToTheOwner() = runBlocking {
        configureImage(pngFixture())
        var registered: Bitmap? = null

        val decoded = ImageSessionImporter.decode(
            context = context,
            uri = imageUri,
            onDecoded = { registered = it }
        )

        try {
            assertNotNull(registered)
            assertSame(registered, decoded)
            assertFalse(decoded.isRecycled)
            assertEquals(48, decoded.width)
            assertEquals(24, decoded.height)
        } finally {
            decoded.recycle()
        }
    }

    @Test
    fun pngWithoutExifMetadataFallsBackToNormalOrientation() = runBlocking {
        configureImage(pngFixture())
        val decoded = ImageSessionImporter.decode(context, imageUri, onDecoded = {})
        try {
            assertEquals(48, decoded.width)
            assertEquals(24, decoded.height)
            assertEquals(Color.CYAN, decoded.getPixel(8, 8))
        } finally {
            decoded.recycle()
        }
    }

    @Test
    fun nonImageMimeTypeIsRejectedBeforeBitmapOwnershipIsTransferred() = runBlocking {
        configureImage(pngFixture(), mimeType = "text/plain")
        var callbackInvoked = false

        try {
            ImageSessionImporter.decode(context, imageUri, onDecoded = { callbackInvoked = true })
            throw AssertionError("Expected non-image content to be rejected")
        } catch (_: IllegalArgumentException) {
            assertFalse(callbackInvoked)
        }
    }

    @Test
    fun callbackFailureRecyclesTheDecodedBitmap() = runBlocking {
        configureImage(pngFixture())
        var callbackBitmap: Bitmap? = null

        try {
            ImageSessionImporter.decode(
                context = context,
                uri = imageUri,
                onDecoded = {
                    callbackBitmap = it
                    throw IllegalStateException("simulated owner registration failure")
                }
            )
            throw AssertionError("Expected owner registration failure")
        } catch (failure: IllegalStateException) {
            assertEquals("simulated owner registration failure", failure.message)
            assertNotNull(callbackBitmap)
            assertTrue(callbackBitmap!!.isRecycled)
        }
    }

    @Test
    fun cancellationAfterRegistrationLeavesThePendingOwnerAbleToRetireUndeliveredBitmap() = runBlocking {
        configureImage(pngFixture())
        val callbackEntered = CountDownLatch(1)
        val releaseCallback = CountDownLatch(1)
        val pendingBitmap = AtomicReference<Bitmap?>(null)

        val decode = async(Dispatchers.Default) {
            ImageSessionImporter.decode(
                context = context,
                uri = imageUri,
                onDecoded = { bitmap ->
                    pendingBitmap.set(bitmap)
                    callbackEntered.countDown()
                    check(releaseCallback.await(5, TimeUnit.SECONDS)) {
                        "Test did not release the ownership callback"
                    }
                }
            )
        }

        assertTrue("Decode callback did not register ownership", callbackEntered.await(5, TimeUnit.SECONDS))
        val registered = pendingBitmap.get()
        assertNotNull(registered)

        // Cancellation happens after ownership registration but before withContext
        // can deliver the Bitmap back to the caller.
        decode.cancel()
        releaseCallback.countDown()
        try {
            decode.await()
            throw AssertionError("Expected dispatcher-boundary cancellation")
        } catch (_: CancellationException) {
            // The caller's pending-import cleanup owns and retires this bitmap.
        } finally {
            pendingBitmap.get()?.let { if (!it.isRecycled) it.recycle() }
        }

        assertTrue("Undelivered bitmap was not retired by its pending owner", registered!!.isRecycled)
    }

    private fun configureImage(bytes: ByteArray, mimeType: String = "image/png") {
        val extras = Bundle().apply { putByteArray("image_bytes", bytes) }
        context.contentResolver.call(imageUri, "configure_image", mimeType, extras)
        bytes.fill(0)
    }

    private fun pngFixture(): ByteArray {
        val bitmap = Bitmap.createBitmap(48, 24, Bitmap.Config.ARGB_8888).apply {
            eraseColor(Color.CYAN)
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
