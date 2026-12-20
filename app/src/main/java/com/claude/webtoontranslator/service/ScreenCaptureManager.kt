package com.claude.webtoontranslator.service

import android.graphics.Bitmap
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.ImageReader
import android.media.projection.MediaProjection
import android.os.Handler
import android.os.Looper
import android.util.DisplayMetrics
import kotlin.coroutines.resume
import kotlin.coroutines.suspendCoroutine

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
        imageReader = reader

        virtualDisplay = mediaProjection.createVirtualDisplay(
            "WebtoonTranslatorCapture",
            width, height, density,
            android.hardware.display.DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
            reader.surface, null, handler
        )
    }

    suspend fun captureFrame(): Bitmap? = suspendCoroutine { cont ->
        val reader = imageReader
        if (reader == null) {
            cont.resume(null)
            return@suspendCoroutine
        }

        var image: android.media.Image? = null
        var paddedBitmap: Bitmap? = null
        try {
            // Drain to the freshest available frame.
            image = reader.acquireLatestImage()
            val frame = image
            if (frame == null) {
                cont.resume(null)
                return@suspendCoroutine
            }

            val plane = frame.planes.firstOrNull()
            if (plane == null) {
                cont.resume(null)
                return@suspendCoroutine
            }

            val pixelStride = plane.pixelStride
            if (pixelStride <= 0) {
                cont.resume(null)
                return@suspendCoroutine
            }
            val rowPadding = plane.rowStride - pixelStride * frame.width
            val paddedWidth = frame.width + (rowPadding / pixelStride)
            if (paddedWidth <= 0 || frame.height <= 0) {
                cont.resume(null)
                return@suspendCoroutine
            }

            paddedBitmap = Bitmap.createBitmap(
                paddedWidth,
                frame.height,
                Bitmap.Config.ARGB_8888
            )
            paddedBitmap?.copyPixelsFromBuffer(plane.buffer)

            val source = paddedBitmap ?: run {
                cont.resume(null)
                return@suspendCoroutine
            }
            val cropWidth = metrics.widthPixels.coerceAtMost(source.width)
            val cropHeight = metrics.heightPixels.coerceAtMost(source.height)
            if (cropWidth <= 0 || cropHeight <= 0) {
                cont.resume(null)
                return@suspendCoroutine
            }

            val result = if (source.width != cropWidth || source.height != cropHeight) {
                Bitmap.createBitmap(source, 0, 0, cropWidth, cropHeight).also {
                    source.recycle()
                    paddedBitmap = null
                }
            } else {
                source.also { paddedBitmap = null }
            }
            cont.resume(result)
        } catch (_: Exception) {
            paddedBitmap?.let { if (!it.isRecycled) it.recycle() }
            paddedBitmap = null
            cont.resume(null)
        } finally {
            // ImageReader buffers must be released even if bitmap allocation or
            // pixel copying fails; otherwise repeated captures can stall.
            image?.close()
            paddedBitmap?.let { if (!it.isRecycled) it.recycle() }
            paddedBitmap = null
        }
    }

    fun stop() {
        virtualDisplay?.release()
        imageReader?.close()
        virtualDisplay = null
        imageReader = null
    }
}
