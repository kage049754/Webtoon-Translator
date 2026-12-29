package com.claude.webtoontranslator.service

import android.graphics.Bitmap
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.ImageReader
import android.media.projection.MediaProjection
import android.os.Handler
import android.os.Looper
import android.util.DisplayMetrics
import kotlinx.coroutines.delay
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive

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
    @Volatile private var imageReader: ImageReader? = null
    private var captureWidth = 0
    private var captureHeight = 0
    private var packedBuffer: java.nio.ByteBuffer? = null
    private var virtualDisplay: VirtualDisplay? = null
    private val handler = Handler(Looper.getMainLooper())

    @Synchronized fun start() {
        val width = metrics.widthPixels
        val height = metrics.heightPixels
        val density = metrics.densityDpi
        captureWidth = width
        captureHeight = height

        val reader = ImageReader.newInstance(width, height, android.graphics.PixelFormat.RGBA_8888, 2)
        imageReader = reader

        try {
            virtualDisplay = mediaProjection.createVirtualDisplay(
                "WebtoonTranslatorCapture",
                width, height, density,
                DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
                reader.surface, null, handler
            )
        } catch (e: Exception) {
            reader.close()
            imageReader = null
            throw e
        }
    }

    /** Resize the existing virtual display when the physical display changes. */
    @Synchronized fun resize(width: Int, height: Int, densityDpi: Int): Boolean {
        if (width == captureWidth && height == captureHeight) return true
        if (width <= 0 || height <= 0) return false
        val display = virtualDisplay ?: return false
        val replacement = try {
            ImageReader.newInstance(width, height, android.graphics.PixelFormat.RGBA_8888, 2)
        } catch (_: Exception) {
            return false
        }
        val previous = imageReader
        return try {
            display.resize(width, height, densityDpi)
            display.setSurface(replacement.surface)
            imageReader = replacement
            captureWidth = width
            captureHeight = height
            previous?.close()
            true
        } catch (_: Exception) {
            replacement.close()
            false
        }
    }

    suspend fun captureFrame(): Bitmap? {
        repeat(4) { attempt ->
            currentCoroutineContext().ensureActive()
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) { acquireFrame() }?.let { return it }
            if (attempt < 3) delay(60)
        }
        return null
    }

    @Synchronized private fun acquireFrame(): Bitmap? {
        val reader = imageReader ?: return null
        val image = try { reader.acquireLatestImage() } catch (_: Exception) { null } ?: return null
        return try {
            val plane = image.planes.firstOrNull() ?: return null
            if (plane.pixelStride != 4 || image.width <= 0 || image.height <= 0) return null
            val width = image.width
            val height = image.height
            val rowBytes = width * 4
            val source = plane.buffer.duplicate()
            val originalLimit = source.limit()
            val required = rowBytes.toLong() * height
            if (required > Int.MAX_VALUE) return null
            val packed = packedBuffer?.takeIf { it.capacity() >= required.toInt() }
                ?: java.nio.ByteBuffer.allocateDirect(required.toInt()).also { packedBuffer = it }
            packed.clear()
            packed.limit(required.toInt())
            for (row in 0 until height) {
                val offset = row * plane.rowStride
                if (offset + rowBytes > originalLimit) return null
                source.position(offset)
                source.limit(offset + rowBytes)
                packed.put(source)
                source.limit(originalLimit)
            }
            packed.flip()
            Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).apply {
                copyPixelsFromBuffer(packed)
            }
        } catch (_: Exception) {
            null
        } finally {
            image.close()
        }
    }

    @Synchronized fun stop() {
        packedBuffer = null
        virtualDisplay?.release()
        imageReader?.close()
        virtualDisplay = null
        imageReader = null
    }
}
