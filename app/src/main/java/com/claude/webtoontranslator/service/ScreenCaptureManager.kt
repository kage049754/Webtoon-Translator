package com.claude.webtoontranslator.service

import android.graphics.Bitmap
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.ImageReader
import android.media.projection.MediaProjection
import android.os.Handler
import android.os.Looper
import android.util.DisplayMetrics
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Wraps MediaProjection + ImageReader to grab a single screen frame on demand.
 * The virtual display stays alive for the life of the projection session (required
 * by the platform); we simply pull the latest frame each time [captureFrame] is
 * called rather than tearing everything down between captures.
 */
class ScreenCaptureManager(
    private val mediaProjection: MediaProjection,
    private val metrics: DisplayMetrics
) {
    private var imageReader: ImageReader? = null
    private var virtualDisplay: VirtualDisplay? = null
    private val handler = Handler(Looper.getMainLooper())

    fun start() {
        val width = metrics.widthPixels
        val height = metrics.heightPixels
        val density = metrics.densityDpi

        val reader = ImageReader.newInstance(width, height, android.graphics.PixelFormat.RGBA_8888, 2)
        try {
            val display = mediaProjection.createVirtualDisplay(
                "IRISORA-Capture",
                width, height, density,
                android.hardware.display.DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
                reader.surface, null, handler
            ) ?: throw IllegalStateException("MediaProjection did not create a virtual display")

            imageReader = reader
            virtualDisplay = display
        } catch (failure: Throwable) {
            runCatching { reader.close() }
            throw failure
        }
    }

    suspend fun captureFrame(): Bitmap? = withContext(Dispatchers.Default) {
        val reader = imageReader ?: return@withContext null
        var image: android.media.Image? = null
        var paddedBitmap: Bitmap? = null

        try {
            // Drain to the freshest available frame. Pixel copying and bitmap
            // allocation run off the main thread to keep the overlay responsive.
            image = reader.acquireLatestImage()
            val frame = image ?: return@withContext null
            val plane = frame.planes.firstOrNull() ?: return@withContext null
            val pixelStride = plane.pixelStride
            if (pixelStride <= 0) return@withContext null

            val rowPadding = plane.rowStride - pixelStride * frame.width
            val paddedWidth = frame.width + rowPadding / pixelStride
            if (paddedWidth <= 0 || frame.height <= 0) return@withContext null

            val source = Bitmap.createBitmap(
                paddedWidth,
                frame.height,
                Bitmap.Config.ARGB_8888
            )
            paddedBitmap = source
            source.copyPixelsFromBuffer(plane.buffer)

            val cropWidth = metrics.widthPixels.coerceAtMost(source.width)
            val cropHeight = metrics.heightPixels.coerceAtMost(source.height)
            if (cropWidth <= 0 || cropHeight <= 0) return@withContext null

            if (source.width != cropWidth || source.height != cropHeight) {
                Bitmap.createBitmap(source, 0, 0, cropWidth, cropHeight).also {
                    source.recycle()
                    paddedBitmap = null
                }
            } else {
                source.also { paddedBitmap = null }
            }
        } catch (cancelled: kotlinx.coroutines.CancellationException) {
            // Never convert coroutine cancellation into an ordinary empty frame.
            throw cancelled
        } catch (_: Exception) {
            null
        } finally {
            // ImageReader buffers and temporary padded bitmaps must be released
            // on every exit path, including invalid frame dimensions.
            runCatching { image?.close() }
            paddedBitmap?.let { bitmap ->
                if (!bitmap.isRecycled) runCatching { bitmap.recycle() }
            }
            paddedBitmap = null
        }
    }

    fun stop() {
        // Release independently: a failure in one platform resource must not
        // prevent the other resource from being closed.
        try {
            virtualDisplay?.release()
        } finally {
            virtualDisplay = null
            try {
                imageReader?.close()
            } finally {
                imageReader = null
            }
        }
    }
}
