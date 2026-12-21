package com.claude.webtoontranslator.service

import android.graphics.Bitmap
import android.content.Context
import android.graphics.PixelFormat
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.os.Build
import android.media.ImageReader
import android.media.projection.MediaProjection
import android.os.Handler
import android.os.Looper
import android.util.DisplayMetrics
import android.view.Display
import android.view.WindowManager
import com.claude.webtoontranslator.util.InFlightResourceRetainer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Captures the current physical display through a persistent MediaProjection
 * virtual display. When the device rotates or its density changes, the virtual
 * display and ImageReader are resized together so captures keep matching the
 * current screen geometry.
 */
class ScreenCaptureManager(
    private val context: Context,
    private val mediaProjection: MediaProjection,
    private val displayManager: DisplayManager
) {
    private val windowManager = context.getSystemService(WindowManager::class.java)
        ?: throw IllegalStateException("Window manager unavailable")
    private val captureLock = Any()
    // captureLock serializes reader lookup/lease acquisition against retirement.
    // Closed readers therefore need not be retained in the helper's identity set.
    private val readerRetainer = InFlightResourceRetainer<ImageReader>(
        closeResource = { reader -> runCatching { reader.close() } },
        rememberClosedResources = false
    )
    private val handler = Handler(Looper.getMainLooper())

    @Volatile private var imageReader: ImageReader? = null
    @Volatile private var geometry = CaptureDisplayGeometry(
        context.resources.displayMetrics.widthPixels,
        context.resources.displayMetrics.heightPixels,
        context.resources.configuration.densityDpi
    )
    @Volatile private var capturedContentSize: Pair<Int, Int>? = null
    private var virtualDisplay: VirtualDisplay? = null
    private var displayListenerRegistered = false

    private val displayListener = object : DisplayManager.DisplayListener {
        override fun onDisplayAdded(displayId: Int) = Unit
        override fun onDisplayRemoved(displayId: Int) = Unit

        override fun onDisplayChanged(displayId: Int) {
            if (displayId == Display.DEFAULT_DISPLAY) {
                updateDisplayGeometry()
            }
        }
    }

    fun start() {
        if (virtualDisplay != null) return

        displayManager.registerDisplayListener(displayListener, handler)
        displayListenerRegistered = true

        var reader: ImageReader? = null
        try {
            val startGeometry = readCurrentGeometry() ?: geometry
            require(startGeometry.isValid()) { "Display geometry is invalid" }
            reader = newImageReader(startGeometry)

            val display = mediaProjection.createVirtualDisplay(
                "IRISORA-Capture",
                startGeometry.widthPixels,
                startGeometry.heightPixels,
                startGeometry.densityDpi,
                DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
                reader.surface,
                null,
                handler
            ) ?: throw IllegalStateException("MediaProjection did not create a virtual display")

            synchronized(captureLock) {
                geometry = startGeometry
                imageReader = reader
                virtualDisplay = display
            }
        } catch (failure: Throwable) {
            runCatching { reader?.close() }
            unregisterDisplayListener()
            throw failure
        }
    }

    private fun readCurrentGeometry(): CaptureDisplayGeometry? {
        val densityDpi = context.resources.configuration.densityDpi

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            // MediaProjection needs the largest display area, not the app's
            // current multi-window bounds. Android 11+ exposes this directly.
            val bounds = windowManager.getMaximumWindowMetrics().bounds
            return CaptureDisplayGeometryPolicy.fromBounds(
                bounds.width(),
                bounds.height(),
                densityDpi
            )
        }

        // Keep Android 7–10 support without depending on deprecated display
        // metrics APIs on newer platform versions.
        val display = displayManager.getDisplay(Display.DEFAULT_DISPLAY) ?: return null
        val current = DisplayMetrics()
        @Suppress("DEPRECATION")
        display.getRealMetrics(current)
        return CaptureDisplayGeometryPolicy.fromBounds(
            current.widthPixels,
            current.heightPixels,
            densityDpi
        )
    }

    private fun newImageReader(target: CaptureDisplayGeometry): ImageReader =
        ImageReader.newInstance(
            target.widthPixels,
            target.heightPixels,
            PixelFormat.RGBA_8888,
            2
        )

    /**
     * Swap to a reader with the new geometry before closing the old reader.
     * captureFrame acquires its Image while holding captureLock, so a rotation
     * cannot close a reader between selecting it and acquiring the frame.
     */
    private fun updateDisplayGeometry() {
        val displayGeometry = readCurrentGeometry() ?: return
        val contentSize = capturedContentSize
        val nextGeometry = contentSize?.let { (width, height) ->
            CaptureDisplayGeometryPolicy.forCapturedContent(
                displayGeometry,
                width,
                height
            )
        } ?: displayGeometry
        reconfigureCapture(nextGeometry)
    }

    /**
     * Android 14+ can capture a single app window rather than the full display.
     * The projection callback supplies that window's actual dimensions; retain
     * them across physical display density/rotation changes until the platform
     * reports a new captured-content size.
     */
    fun updateCapturedContentSize(width: Int, height: Int) {
        val displayGeometry = readCurrentGeometry() ?: geometry
        val nextGeometry = CaptureDisplayGeometryPolicy.forCapturedContent(
            displayGeometry,
            width,
            height
        ) ?: return

        capturedContentSize = width to height
        reconfigureCapture(nextGeometry)
    }

    private fun reconfigureCapture(nextGeometry: CaptureDisplayGeometry) {
        val currentGeometry = geometry
        if (!CaptureDisplayGeometryPolicy.requiresReconfigure(currentGeometry, nextGeometry)) return

        val nextReader = try {
            newImageReader(nextGeometry)
        } catch (_: Exception) {
            return
        }

        synchronized(captureLock) {
            val display = virtualDisplay
            val previousReader = imageReader
            val previousGeometry = geometry
            if (display == null || previousReader == null) {
                runCatching { nextReader.close() }
                return
            }

            try {
                display.resize(
                    nextGeometry.widthPixels,
                    nextGeometry.heightPixels,
                    nextGeometry.densityDpi
                )
                display.setSurface(nextReader.surface)

                imageReader = nextReader
                geometry = nextGeometry
                readerRetainer.retire(previousReader)
            } catch (_: Exception) {
                // Roll back to the last known working surface/size if the
                // platform rejects a rotation or captured-window update.
                runCatching {
                    display.resize(
                        previousGeometry.widthPixels,
                        previousGeometry.heightPixels,
                        previousGeometry.densityDpi
                    )
                }
                runCatching { display.setSurface(previousReader.surface) }
                runCatching { nextReader.close() }
            }
        }
    }

    private fun unregisterDisplayListener() {
        if (!displayListenerRegistered) return
        displayListenerRegistered = false
        runCatching { displayManager.unregisterDisplayListener(displayListener) }
    }

    suspend fun captureFrame(): Bitmap? = withContext(Dispatchers.Default) {
        var acquiredImage: android.media.Image? = null
        var leasedReader: ImageReader? = null
        var paddedBitmap: Bitmap? = null

        try {
            val snapshot = synchronized(captureLock) {
                val reader = imageReader ?: return@synchronized null
                val frame = reader.acquireLatestImage() ?: return@synchronized null

                // Keep the reader alive until the acquired Image has been closed
                // and its plane buffer is no longer being read below.
                acquiredImage = frame
                readerRetainer.acquire(reader)
                leasedReader = reader
                frame to geometry
            } ?: return@withContext null

            val frame = snapshot.first
            val frameGeometry = snapshot.second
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

            val cropWidth = CaptureDisplayGeometryPolicy.cropWidth(source.width, frameGeometry)
            val cropHeight = CaptureDisplayGeometryPolicy.cropHeight(source.height, frameGeometry)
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
            throw cancelled
        } catch (_: Exception) {
            null
        } finally {
            // Close the Image before releasing its reader lease. Once the final
            // lease is released, a retired ImageReader can safely be closed.
            runCatching { acquiredImage?.close() }
            leasedReader?.let { reader -> readerRetainer.release(reader) }
            paddedBitmap?.let { bitmap ->
                if (!bitmap.isRecycled) runCatching { bitmap.recycle() }
            }
            paddedBitmap = null
        }
    }

    fun stop() {
        unregisterDisplayListener()
        synchronized(captureLock) {
            val display = virtualDisplay
            virtualDisplay = null
            runCatching { display?.release() }

            val reader = imageReader
            imageReader = null
            if (reader != null) readerRetainer.retire(reader)
        }
    }
}
