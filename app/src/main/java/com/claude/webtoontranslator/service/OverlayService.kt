package com.claude.webtoontranslator.service

import android.app.Activity
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.Rect
import android.graphics.drawable.GradientDrawable
import android.hardware.display.DisplayManager
import android.view.Display
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.util.DisplayMetrics
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.TextView
import android.widget.Toast
import androidx.core.app.NotificationCompat
import com.claude.webtoontranslator.MainActivity
import com.claude.webtoontranslator.R
import com.claude.webtoontranslator.ocr.OnlineTranslationManager
import com.claude.webtoontranslator.ocr.TextBlockResult
import com.claude.webtoontranslator.ocr.TextRecognitionManager
import com.claude.webtoontranslator.ocr.TranslationManager
import com.claude.webtoontranslator.ocr.GeminiTranslationManager
import com.claude.webtoontranslator.util.SettingsDataStore
import com.claude.webtoontranslator.util.TranslationTextValidator
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

class OverlayService : Service() {

    companion object {
        const val EXTRA_RESULT_CODE = "extra_result_code"
        const val EXTRA_RESULT_DATA = "extra_result_data"
        const val CHANNEL_ID = "overlay_translator_channel"
        const val NOTIFICATION_ID = 1001

        private const val CLICK_DRAG_THRESHOLD = 12

        // Five quick taps completely closes the service.
        private const val CLOSE_TAP_COUNT = 5
        private const val TAP_RESET_DELAY = 1800L
    }

    /*
     * Button cycle:
     *
     * START  -> ▶
     * READY  -> 🔍
     * SCAN   -> …
     * RESULT -> ⏹
     */
    private enum class State {
        START,
        READY,
        WORKING,
        SHOWING
    }

    private lateinit var windowManager: WindowManager

    private var mediaProjection: MediaProjection? = null
    private var captureManager: ScreenCaptureManager? = null

    private val textRecognitionManager =
        TextRecognitionManager()

    private val translationManager =
        TranslationManager()

    private val onlineTranslationManager =
        OnlineTranslationManager()

    private val geminiTranslationManager =
        GeminiTranslationManager()

    private lateinit var settingsDataStore: SettingsDataStore

    private val serviceScope =
        CoroutineScope(
            Dispatchers.Main + kotlinx.coroutines.SupervisorJob()
        )

    private var buttonView: TextView? = null
    private var buttonParams: WindowManager.LayoutParams? = null

    private var overlayView: TranslationOverlayView? = null
    private var overlayParams: WindowManager.LayoutParams? = null

    private var areaSelectorView: ScanAreaSelectorView? = null
    private var areaSelectorParams: WindowManager.LayoutParams? = null

    private var state = State.READY

    private val frameChanges = FrameChangeDetector()
    private var lastOverlayItems: List<OverlayItem> = emptyList()

    private var liveScanJob: Job? = null

    private fun startLiveTranslation() {
        if (liveScanJob?.isActive == true) return
        liveScanJob = serviceScope.launch {
            var refreshCount = 0
            while (state == State.SHOWING && settingsDataStore.liveScanning.first()) {
                delay(1600)
                val previousView = overlayView
                try {
                    // Wait for the overlay to leave the captured display.
                    previousView?.visibility = View.INVISIBLE
                    delay(200)
                    val frame = captureManager?.captureFrame() ?: continue
                    val mode = settingsDataStore.scanMode.first()
                    val scan = prepareScanBitmap(frame, mode) ?: continue
                    // Periodic full scans recover changes missed by sparse sampling.
                    refreshCount++
                    if (refreshCount >= 12) {
                        refreshCount = 0
                        processBitmap(scan.bitmap, scan.offsetX, scan.offsetY, frame)
                        continue
                    }
                    val signature = sampleFrame(scan.bitmap, settingsDataStore.performanceMode.first(), scan.offsetX, scan.offsetY)
                    val change = frameChanges.changedRegion(signature) ?: continue
                    refreshChangedArea(frame, scan, change)
                } catch (e: kotlinx.coroutines.CancellationException) {
                    throw e
                } catch (_: Exception) {
                    // A failed refresh leaves the last successful overlay visible.
                } finally {
                    if (overlayView === previousView) previousView?.visibility = View.VISIBLE
                }
            }
        }
    }

    private fun stopLiveTranslation() {
        liveScanJob?.cancel()
        liveScanJob = null
    }

    private val holdCloseHandler = Handler(Looper.getMainLooper())
    private var holdCloseTriggered = false
    private val closeByHoldRunnable = Runnable {
        holdCloseTriggered = true
        Toast.makeText(
            this,
            "Closing IRISORA",
            Toast.LENGTH_SHORT
        ).show()
        stopSelf()
    }

    private val displayListener = object : DisplayManager.DisplayListener {
        override fun onDisplayAdded(displayId: Int) = Unit
        override fun onDisplayRemoved(displayId: Int) = Unit

        override fun onDisplayChanged(displayId: Int) {
            if (displayId != Display.DEFAULT_DISPLAY) return
            if (capturedContentResizeHandled) return
            val capture = captureManager ?: return
            val metrics = DisplayMetrics()
            @Suppress("DEPRECATION")
            windowManager.defaultDisplay.getRealMetrics(metrics)
            if (metrics.widthPixels == captureSizeX && metrics.heightPixels == captureSizeY) return
            manualScanJob?.cancel()
            manualScanJob = null
            removeAreaSelector()
            clearOverlay()
            if (capture.resize(metrics.widthPixels, metrics.heightPixels, metrics.densityDpi)) {
                captureSizeX = metrics.widthPixels
                captureSizeY = metrics.heightPixels
                buttonParams?.let { params ->
                    val button = buttonView ?: return@let
                    params.x = params.x.coerceIn(0, (metrics.widthPixels - params.width).coerceAtLeast(0))
                    params.y = params.y.coerceIn(0, (metrics.heightPixels - params.height).coerceAtLeast(0))
                    try { windowManager.updateViewLayout(button, params) } catch (_: Exception) { }
                }
            } else {
                Toast.makeText(this@OverlayService, "Display changed. Restart the overlay to capture again.", Toast.LENGTH_LONG).show()
                stopSelf()
            }
        }
    }
    private var captureSizeX = 0
    private var captureSizeY = 0
    // Once Android reports captured-content dimensions, let MediaProjection own
    // resize events (important when the user shares a single app window).
    private var capturedContentResizeHandled = false

    override fun onCreate() {
        super.onCreate()

        windowManager =
            getSystemService(
                WINDOW_SERVICE
            ) as WindowManager

        settingsDataStore =
            SettingsDataStore(this)

        createNotificationChannel()
        getSystemService(DisplayManager::class.java)
            .registerDisplayListener(displayListener, Handler(Looper.getMainLooper()))
    }

    override fun onStartCommand(
        intent: Intent?,
        flags: Int,
        startId: Int
    ): Int {

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(NOTIFICATION_ID, buildNotification(), foregroundServiceType())
        } else {
            startForeground(NOTIFICATION_ID, buildNotification())
        }

        val resultCode =
            intent?.getIntExtra(
                EXTRA_RESULT_CODE,
                Activity.RESULT_CANCELED
            ) ?: Activity.RESULT_CANCELED

        val resultData: Intent? =
            if (
                Build.VERSION.SDK_INT >=
                Build.VERSION_CODES.TIRAMISU
            ) {

                intent?.getParcelableExtra(
                    EXTRA_RESULT_DATA,
                    Intent::class.java
                )

            } else {

                @Suppress("DEPRECATION")
                intent?.getParcelableExtra(
                    EXTRA_RESULT_DATA
                )
            }

        if (
            resultCode != Activity.RESULT_OK ||
            resultData == null
        ) {

            Toast.makeText(
                this,
                "Screen capture permission data is missing. Tap Start Overlay again and approve screen capture.",
                Toast.LENGTH_LONG
            ).show()

            stopSelf()

            return START_NOT_STICKY
        }

        val projectionManager =
            getSystemService(
                MEDIA_PROJECTION_SERVICE
            ) as MediaProjectionManager

        val projection = try {

            projectionManager.getMediaProjection(
                resultCode,
                resultData
            )

        } catch (e: SecurityException) {

            Toast.makeText(
                this,
                "Screen capture permission expired. Tap Start Overlay again and approve screen capture.",
                Toast.LENGTH_LONG
            ).show()

            stopSelf()

            return START_NOT_STICKY

        } catch (e: Exception) {

            Toast.makeText(
                this,
                "Couldn't start screen capture: ${e.message}",
                Toast.LENGTH_LONG
            ).show()

            stopSelf()

            return START_NOT_STICKY
        }

        if (projection == null) {

            Toast.makeText(
                this,
                "Screen capture could not be started. Tap Start Overlay again and approve screen capture.",
                Toast.LENGTH_LONG
            ).show()

            stopSelf()

            return START_NOT_STICKY
        }

        mediaProjection = projection

        try {

            addButtonOverlay()

        } catch (e: Exception) {

            Toast.makeText(
                this,
                "Couldn't draw the floating button: ${e.message}. Check \"Display over other apps\" is enabled for this app.",
                Toast.LENGTH_LONG
            ).show()

            stopSelf()

            return START_NOT_STICKY
        }

        try {

            mediaProjection?.registerCallback(
                object : MediaProjection.Callback() {

                    override fun onStop() {
                        stopSelf()
                    }

                    override fun onCapturedContentResize(width: Int, height: Int) {
                        if (width <= 0 || height <= 0) return
                        val capture = captureManager ?: return
                        capturedContentResizeHandled = true
                        manualScanJob?.cancel()
                        manualScanJob = null
                        removeAreaSelector()
                        clearOverlay()
                        if (!capture.resize(width, height, resources.displayMetrics.densityDpi)) {
                            Toast.makeText(
                                this@OverlayService,
                                "Shared content resized. Restart the overlay to continue scanning.",
                                Toast.LENGTH_LONG
                            ).show()
                            stopSelf()
                        }
                    }

                },
                Handler(Looper.getMainLooper())
            )

            val metrics =
                DisplayMetrics()

            @Suppress("DEPRECATION")
            windowManager.defaultDisplay
                .getRealMetrics(metrics)
            captureSizeX = metrics.widthPixels
            captureSizeY = metrics.heightPixels

            mediaProjection?.let { projectionInstance ->

                val capture =
                    ScreenCaptureManager(
                        projectionInstance,
                        metrics
                    )

                capture.start()

                captureManager = capture
            }

        } catch (e: Exception) {

            setButtonLabel("!")

            Toast.makeText(
                this,
                "Screen capture setup failed: ${e.message}",
                Toast.LENGTH_LONG
            ).show()
            stopSelf()
            return START_NOT_STICKY
        }

       setButtonLabel("🔍")
state = State.READY

        return START_NOT_STICKY
    }

    private fun foregroundServiceType(): Int {

        return if (
            Build.VERSION.SDK_INT >=
            Build.VERSION_CODES.Q
        ) {

            ServiceInfo
                .FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION

        } else {

            0
        }
    }

    // =========================================================
    // FLOATING BUTTON
    // =========================================================

    private fun addButtonOverlay() {

        if (buttonView != null) {
            return
        }

        val button =
            TextView(this).apply {

                text = "🔍"

                setTextColor(Color.WHITE)

                textSize = 20f

                gravity = Gravity.CENTER

                val background =
                    GradientDrawable().apply {
                        shape =
                            GradientDrawable.OVAL

                        setColor(
                            Color.parseColor(
                                "#6750A4"
                            )
                        )
                    }

                this.background = background

                alpha = 0.95f

                elevation = 12f
            }

        val sizePx =
            (
                56 *
                    resources
                        .displayMetrics
                        .density
                ).toInt()

        val overlayType =
            if (
                Build.VERSION.SDK_INT >=
                Build.VERSION_CODES.O
            ) {

                WindowManager.LayoutParams
                    .TYPE_APPLICATION_OVERLAY

            } else {

                @Suppress("DEPRECATION")

                WindowManager.LayoutParams
                    .TYPE_PHONE
            }

        val params =
            WindowManager.LayoutParams(
                sizePx,
                sizePx,
                overlayType,
                WindowManager.LayoutParams
                    .FLAG_NOT_FOCUSABLE,
                PixelFormat.TRANSLUCENT
            ).apply {

                gravity =
                    Gravity.TOP or
                        Gravity.START

                x = 0
                y = 300
            }

        var downX = 0f
        var downY = 0f
        var startX = 0
        var startY = 0
        var isDrag = false

        button.setOnTouchListener { _, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    downX = event.rawX
                    downY = event.rawY
                    startX = params.x
                    startY = params.y
                    isDrag = false
                    holdCloseTriggered = false
                    holdCloseHandler.removeCallbacks(closeByHoldRunnable)
                    holdCloseHandler.postDelayed(closeByHoldRunnable, 3_000L)
                    true
                }

                MotionEvent.ACTION_MOVE -> {
                    val dx = (event.rawX - downX).toInt()
                    val dy = (event.rawY - downY).toInt()

                    if (abs(dx) > CLICK_DRAG_THRESHOLD || abs(dy) > CLICK_DRAG_THRESHOLD) {
                        isDrag = true
                        holdCloseHandler.removeCallbacks(closeByHoldRunnable)
                        params.x = startX + dx
                        params.y = startY + dy
                        try {
                            windowManager.updateViewLayout(button, params)
                        } catch (_: Exception) {
                        }
                    }
                    true
                }

                MotionEvent.ACTION_UP -> {
                    holdCloseHandler.removeCallbacks(closeByHoldRunnable)
                    if (!isDrag && !holdCloseTriggered) {
                        onButtonTapped()
                    }
                    true
                }

                MotionEvent.ACTION_CANCEL -> {
                    holdCloseHandler.removeCallbacks(closeByHoldRunnable)
                    true
                }

                else -> false
            }
        }

        windowManager.addView(
            button,
            params
        )

        buttonView = button
        buttonParams = params
    }

    private var manualScanJob: Job? = null

    private fun launchManualScan(block: suspend kotlinx.coroutines.CoroutineScope.() -> Unit) {
        manualScanJob = serviceScope.launch {
            try {
                block()
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (_: Exception) {
                state = State.READY
                setButtonLabel("!")
                Toast.makeText(this@OverlayService, "Scan failed. Please try again.", Toast.LENGTH_LONG).show()
            } finally {
                if (currentCoroutineContext()[Job] === manualScanJob) manualScanJob = null
            }
        }
    }

    private fun onButtonTapped() {
        when (state) {
            State.START -> {
                state = State.READY
                setButtonLabel("🔍")
            }

            State.READY -> {
                runCaptureAndTranslate()
            }

            State.WORKING -> {
                manualScanJob?.cancel()
                manualScanJob = null
                removeAreaSelector()
                clearOverlay()
            }

            State.SHOWING -> {
                clearOverlay()
                state = State.READY
                setButtonLabel("🔍")
            }
        }
    }

    // =========================================================
    // CAPTURE + SCAN AREA
    // =========================================================

    private fun runCaptureAndTranslate() {

        val capture =
            captureManager ?: return

        state = State.WORKING

        setButtonLabel("⏹")

        launchManualScan {

            try {

                val fullBitmap =
                    capture.captureFrame()

                if (fullBitmap == null) {

                    setButtonLabel("!")
                    state = State.READY

                    return@launchManualScan
                }

                /*
                 * Check the selected scan mode.
                 */
                val scanMode =
                    settingsDataStore
                        .scanMode
                        .first()

                if (
                    scanMode ==
                    "select_area"
                ) {

                    /*
                     * User selected "Select Area".
                     * Show selector first.
                     */
                    state = State.READY

                    setButtonLabel("🔍")

                    showAreaSelector(
                        fullBitmap
                    )

                    return@launchManualScan
                }

                val scanData =
                    prepareScanBitmap(
                        fullBitmap,
                        scanMode
                    )

                if (scanData == null) {

                    state = State.READY
                    setButtonLabel("🔍")

                    Toast.makeText(
                        this@OverlayService,
                        "No saved scan area. Select an area first.",
                        Toast.LENGTH_LONG
                    ).show()

                    return@launchManualScan
                }

                processBitmap(
                    scanData.bitmap,
                    scanData.offsetX,
                    scanData.offsetY,
                    fullBitmap
                )

            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {

                setButtonLabel("!")
                state = State.READY

                Toast.makeText(
                    this@OverlayService,
                    "Scan failed: ${e.message}",
                    Toast.LENGTH_LONG
                ).show()
            }
        }
    }

    private data class ScanBitmapData(
        val bitmap: Bitmap,
        val offsetX: Int,
        val offsetY: Int
    )

    private suspend fun prepareScanBitmap(
        fullBitmap: Bitmap,
        mode: String
    ): ScanBitmapData? {

        if (
            mode ==
            "whole_screen"
        ) {

            return ScanBitmapData(
                bitmap = fullBitmap,
                offsetX = 0,
                offsetY = 0
            )
        }

        /*
         * Use the last saved area.
         */
        val hasArea =
            settingsDataStore
                .hasSavedArea
                .first()

        if (!hasArea) {
            return null
        }

        val left =
            settingsDataStore
                .areaLeft
                .first()

        val top =
            settingsDataStore
                .areaTop
                .first()

        val right =
            settingsDataStore
                .areaRight
                .first()

        val bottom =
            settingsDataStore
                .areaBottom
                .first()

        val safeLeft =
            left.coerceIn(
                0,
                fullBitmap.width - 1
            )

        val safeTop =
            top.coerceIn(
                0,
                fullBitmap.height - 1
            )

        val safeRight =
            right.coerceIn(
                safeLeft + 1,
                fullBitmap.width
            )

        val safeBottom =
            bottom.coerceIn(
                safeTop + 1,
                fullBitmap.height
            )

        val width =
            safeRight - safeLeft

        val height =
            safeBottom - safeTop

        if (
            width < 10 ||
            height < 10
        ) {
            return null
        }

        val cropped =
            Bitmap.createBitmap(
                fullBitmap,
                safeLeft,
                safeTop,
                width,
                height
            )

        return ScanBitmapData(
            bitmap = cropped,
            offsetX = safeLeft,
            offsetY = safeTop
        )
    }

    private suspend fun refreshChangedArea(frame: Bitmap, scan: ScanBitmapData, change: FrameRegion) {
        val bounds = FrameRegion(scan.offsetX, scan.offsetY, scan.offsetX + scan.bitmap.width, scan.offsetY + scan.bitmap.height)
        val bubbles = lastOverlayItems.map { FrameRegion(it.box.left, it.box.top, it.box.right, it.box.bottom) }
        val plan = ScanRegionPlanner.plan(bounds, change, bubbles)
        val region = plan.crop
        if (region == null) {
            processBitmap(scan.bitmap, scan.offsetX, scan.offsetY, frame)
            return
        }
        val retained = plan.retainedIndices.map { lastOverlayItems[it] }
        val crop = Bitmap.createBitmap(frame, region.left, region.top, region.right - region.left, region.bottom - region.top)
        processBitmap(crop, region.left, region.top, frame, retained, scan.bitmap, scan.offsetX, scan.offsetY)
    }

    private suspend fun processBitmap(
        bitmap: Bitmap,
        offsetX: Int,
        offsetY: Int,
        fullBitmap: Bitmap,
        retained: List<OverlayItem> = emptyList(),
        cacheBitmap: Bitmap = bitmap,
        cacheOffsetX: Int = offsetX,
        cacheOffsetY: Int = offsetY
    ) {
        val performanceMode = settingsDataStore.performanceMode.first()
        val sourceHint = settingsDataStore.sourceLanguage.first()
        val ocrBitmap = bitmap

        val blocks =
            withContext(Dispatchers.Default) {
                textRecognitionManager.recognize(ocrBitmap, performanceMode, sourceHint)
            }

        /*
         * Move OCR coordinates back to the
         * original full-screen coordinates.
         */
        val adjustedBlocks =
            blocks.map { block ->

                val adjustedRect =
                    Rect(
                        block.boundingBox
                    )

                adjustedRect.offset(
                    offsetX,
                    offsetY
                )

                TextBlockResult(
                    text = block.text,
                    boundingBox =
                        adjustedRect
                )
            }

        val mode =
            settingsDataStore
                .translationMode
                .first()

        val newOverlayItems =
            if (
                mode ==
                "online"
            ) {

                val targetLang =
                    settingsDataStore
                        .onlineTargetLanguage
                        .first()

                buildOnlineOverlayItems(
                    adjustedBlocks,
                    fullBitmap,
                    targetLang,
                    sourceHint
                )

            } else {

                buildOfflineOverlayItems(
                    adjustedBlocks,
                    fullBitmap,
                    sourceHint
                )
            }

        // Each recognized speech bubble remains a separate positioned overlay item.
        val overlayItems =
            (retained + newOverlayItems).distinctBy { it.box.toString() + ":" + it.translatedText }

        currentCoroutineContext().ensureActive()
        val signature = sampleFrame(cacheBitmap, performanceMode, cacheOffsetX, cacheOffsetY)
        currentCoroutineContext().ensureActive()
        frameChanges.remember(signature)
        lastOverlayItems = overlayItems

        if (
            overlayItems.isEmpty()
        ) {
            removeOverlayView()
            stopLiveTranslation()

            setButtonLabel(
                if (
                    mode ==
                    "online"
                ) {
                    "N/A"
                } else {
                    "EN?"
                }
            )

            if (state != State.SHOWING) {
                val message = if (adjustedBlocks.isEmpty()) {
                    "No readable text found. Try selecting a smaller area."
                } else if (mode == "offline") {
                    "No translation available. Check installed language models in Settings."
                } else {
                    "No translation available. Check your connection and translation settings."
                }
                Toast.makeText(this, message, Toast.LENGTH_LONG).show()
            }
            state = State.READY

            return
        }

        showOverlay(
            overlayItems
        )

        setButtonLabel("⏹")

        state = State.SHOWING
        if (settingsDataStore.liveScanning.first()) startLiveTranslation()
    }

    private suspend fun sampleFrame(bitmap: Bitmap, mode: String, originX: Int, originY: Int): FrameSignature =
        withContext(Dispatchers.Default) {
            val grid = if (mode == "fast") 32 else 48
            val sampled = Bitmap.createScaledBitmap(bitmap, grid, grid, true)
            try {
                val pixels = IntArray(grid * grid)
                sampled.getPixels(pixels, 0, grid, 0, 0, grid, grid)
                FrameSignature(bitmap.width, bitmap.height, originX, originY, grid, pixels)
            } finally {
                if (sampled !== bitmap) sampled.recycle()
            }
        }

    private fun clearFrameCache() {
        frameChanges.reset()
        lastOverlayItems = emptyList()
    }

    // =========================================================
    // AREA SELECTOR
    // =========================================================

    private fun showAreaSelector(
        bitmap: Bitmap
    ) {

        removeAreaSelector()

        val selector =
            ScanAreaSelectorView(
                this
            )

        selector.onSelectionComplete =
            { rect ->

                state = State.WORKING
                setButtonLabel("⏹")
                launchManualScan {

                    settingsDataStore
                        .saveScanArea(
                            rect.left,
                            rect.top,
                            rect.right,
                            rect.bottom
                        )

                    removeAreaSelector()

                    Toast.makeText(
                        this@OverlayService,
                        "Scan area saved",
                        Toast.LENGTH_SHORT
                    ).show()

                    /*
                     * Immediately scan the newly
                     * selected area.
                     */
                    val fullBitmap =
                        captureManager
                            ?.captureFrame()

                    if (
                        fullBitmap == null
                    ) {

                        state = State.READY
                        setButtonLabel("🔍")

                        return@launchManualScan
                    }

                    val scanData =
                        prepareScanBitmap(
                            fullBitmap,
                            "last_selected_area"
                        )

                    if (
                        scanData == null
                    ) {

                        state = State.READY
                        setButtonLabel("🔍")

                        return@launchManualScan
                    }

                    state = State.WORKING
                    setButtonLabel("⏹")

                    processBitmap(
                        scanData.bitmap,
                        scanData.offsetX,
                        scanData.offsetY,
                        fullBitmap
                    )
                }
            }

        selector.onSelectionCancelled =
            {

                removeAreaSelector()

                state = State.READY
                setButtonLabel("🔍")

                Toast.makeText(
                    this,
                    "Area selection cancelled",
                    Toast.LENGTH_SHORT
                ).show()
            }

        val overlayType =
            if (
                Build.VERSION.SDK_INT >=
                Build.VERSION_CODES.O
            ) {

                WindowManager.LayoutParams
                    .TYPE_APPLICATION_OVERLAY

            } else {

                @Suppress("DEPRECATION")

                WindowManager.LayoutParams
                    .TYPE_PHONE
            }

        val params =
            WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.MATCH_PARENT,
                overlayType,
                WindowManager.LayoutParams
                    .FLAG_NOT_FOCUSABLE,
                PixelFormat.TRANSLUCENT
            ).apply {

                gravity =
                    Gravity.TOP or
                        Gravity.START
            }

        windowManager.addView(
            selector,
            params
        )

        areaSelectorView = selector
        areaSelectorParams = params
    }

    private fun removeAreaSelector() {

        areaSelectorView?.let {

            try {

                windowManager
                    .removeView(it)

            } catch (_: Exception) {
            }
        }

        areaSelectorView = null
        areaSelectorParams = null
    }

    // =========================================================
    // OFFLINE TRANSLATION
    // =========================================================

    private suspend fun buildOfflineOverlayItems(
        blocks: List<TextBlockResult>,
        bitmap: Bitmap,
        sourceHint: String
    ): List<OverlayItem> {

        // OCR blocks are independent. Translate them concurrently so a page
        // with many bubbles does not wait for each bubble serially.
        return coroutineScope {
            blocks
                .filter { it.text.any(Char::isLetter) }
                .map { block ->
                    async(Dispatchers.Default) {
                        val result =
                            translationManager.detectAndTranslate(block.text, sourceHint)
                                ?: return@async null

                        if (!TranslationTextValidator.isUsable(block.text, result.translatedText)) {
                            return@async null
                        }

                        OverlayItem(
                            block.boundingBox,
                            result.translatedText,
                            TranslationOverlayView.sampleBackgroundColor(
                                bitmap,
                                block.boundingBox
                            )
                        )
                    }
                }
                .awaitAll()
                .filterNotNull()
        }
    }

    // =========================================================
    // ONLINE TRANSLATION
    // =========================================================

    private suspend fun buildOnlineOverlayItems(
        blocks: List<TextBlockResult>,
        bitmap: Bitmap,
        targetLang: String,
        sourceHint: String
    ): List<OverlayItem> {

        val provider =
            try { settingsDataStore.onlineProvider.first() } catch (_: Exception) { "mymemory" }

        if (provider == "gemini") {
            val apiKey =
                try { settingsDataStore.geminiApiKey.first() } catch (_: Exception) { "" }

            val geminiBlocks =
                blocks.mapIndexed { index, block ->
                    GeminiTranslationManager.InputBlock(index, block.text)
                }

            val results =
                geminiTranslationManager.translatePage(
                    apiKey = apiKey,
                    blocks = geminiBlocks,
                    targetLanguage = targetLang,
                    seriesGlossary = com.claude.webtoontranslator.util.GlossaryParser.parse(settingsDataStore.glossary.first()),
                    model = settingsDataStore.geminiModel.first(),
                    sourceHint = sourceHint
                )

            if (!results.isNullOrEmpty()) {
                val byId = results.associateBy { it.id }
                // Translate missing or unusable items concurrently. The online
                // provider limits its own request concurrency.
                val overlayItems = coroutineScope {
                    blocks.mapIndexed { index, block ->
                        async {
                            val candidate = byId[index]?.translatedText
                            val translation = if (TranslationTextValidator.isUsable(block.text, candidate)) {
                                candidate
                            } else {
                                onlineTranslationManager.translate(block.text, targetLang, sourceHint)
                                    ?.translatedText?.takeIf { TranslationTextValidator.isUsable(block.text, it) }
                            }
                            if (translation.isNullOrBlank()) null else OverlayItem(
                                block.boundingBox, translation,
                                TranslationOverlayView.sampleBackgroundColor(bitmap, block.boundingBox)
                            )
                        }
                    }.awaitAll().filterNotNull()
                }
                if (overlayItems.isNotEmpty()) return overlayItems
            }
        }

        // Reliable no-key fallback: translate OCR blocks concurrently.
        return coroutineScope {
            blocks
                .filter { it.text.any(Char::isLetter) }
                .map { block ->
                    async(Dispatchers.IO) {
                        val result = onlineTranslationManager.translate(block.text, targetLang, sourceHint)
                            ?: return@async null
                        if (!TranslationTextValidator.isUsable(block.text, result.translatedText)) {
                            return@async null
                        }
                        OverlayItem(
                            block.boundingBox,
                            result.translatedText,
                            TranslationOverlayView.sampleBackgroundColor(
                                bitmap,
                                block.boundingBox
                            )
                        )
                    }
                }
                .awaitAll()
                .filterNotNull()
        }
    }

    // TRANSLATION OVERLAY
    // =========================================================

    private fun showOverlay(
        items: List<OverlayItem>
    ) {

        removeOverlayView()

        val view =
            TranslationOverlayView(
                this
            )

        view.items = items

        serviceScope.launch {
            view.overlayOpacity = try { settingsDataStore.opacity.first() } catch (_: Exception) { 0.92f }
            view.fontScale = try { settingsDataStore.fontScale.first() } catch (_: Exception) { 1.0f }
            view.fontFamily = try { settingsDataStore.fontFamily.first() } catch (_: Exception) { "default" }
            view.fontStyle = try { settingsDataStore.fontStyle.first() } catch (_: Exception) { "normal" }
            view.backgroundStyle = try { settingsDataStore.backgroundStyle.first() } catch (_: Exception) { "lens" }
            view.invalidate()
        }

        val overlayType =
            if (
                Build.VERSION.SDK_INT >=
                Build.VERSION_CODES.O
            ) {

                WindowManager.LayoutParams
                    .TYPE_APPLICATION_OVERLAY

            } else {

                @Suppress("DEPRECATION")

                WindowManager.LayoutParams
                    .TYPE_PHONE
            }

        val params =
            WindowManager.LayoutParams(

                WindowManager.LayoutParams.MATCH_PARENT,

                WindowManager.LayoutParams.MATCH_PARENT,

                overlayType,

                WindowManager.LayoutParams
                    .FLAG_NOT_TOUCHABLE or

                    WindowManager.LayoutParams
                        .FLAG_NOT_FOCUSABLE or

                    WindowManager.LayoutParams
                        .FLAG_LAYOUT_IN_SCREEN,

                PixelFormat.TRANSLUCENT
            )

        windowManager.addView(
            view,
            params
        )

        overlayView = view
        overlayParams = params
    }

    private fun clearOverlay() {

        stopLiveTranslation()
        removeOverlayView()
        clearFrameCache()

        setButtonLabel("🔍")

        state = State.READY
    }

    private fun removeOverlayView() {

        overlayView?.let {

            try {

                windowManager
                    .removeView(it)

            } catch (_: Exception) {
            }
        }

        overlayView = null
        overlayParams = null
    }

    // =========================================================
    // BUTTON LABEL
    // =========================================================

    private fun setButtonLabel(
        label: String
    ) {

        buttonView?.text = label
    }

    // =========================================================
    // NOTIFICATION
    // =========================================================

    private fun createNotificationChannel() {

        if (
            Build.VERSION.SDK_INT >=
            Build.VERSION_CODES.O
        ) {

            val channel =
                NotificationChannel(
                    CHANNEL_ID,
                    getString(
                        R.string
                            .notification_channel_name
                    ),
                    NotificationManager
                        .IMPORTANCE_LOW
                )

            val manager =
                getSystemService(
                    NotificationManager::class.java
                )

            manager.createNotificationChannel(
                channel
            )
        }
    }

    private fun buildNotification():
        Notification {

        val pendingIntent =
            PendingIntent.getActivity(
                this,
                0,
                Intent(
                    this,
                    MainActivity::class.java
                ),
                PendingIntent.FLAG_IMMUTABLE
            )

        return NotificationCompat
            .Builder(
                this,
                CHANNEL_ID
            )
            .setContentTitle(
                getString(
                    R.string.app_name
                )
            )
            .setContentText(
                getString(
                    R.string.notification_text
                )
            )
            .setSmallIcon(
                android.R.drawable
                    .ic_menu_view
            )
            .setContentIntent(
                pendingIntent
            )
            .setOngoing(true)
            .build()
    }

    // =========================================================
    // SERVICE LIFECYCLE
    // =========================================================

    override fun onDestroy() {
        getSystemService(DisplayManager::class.java).unregisterDisplayListener(displayListener)

        holdCloseHandler.removeCallbacks(closeByHoldRunnable)
        stopLiveTranslation()
        serviceScope.cancel()

        removeAreaSelector()

        removeOverlayView()

        buttonView?.let {

            try {

                windowManager
                    .removeView(it)

            } catch (_: Exception) {
            }
        }

        buttonView = null

        clearFrameCache()

        captureManager?.stop()
        captureManager = null

        mediaProjection?.stop()
        mediaProjection = null

        textRecognitionManager.close()

        translationManager.close()
        onlineTranslationManager.close()
        geminiTranslationManager.close()

        super.onDestroy()
    }

    override fun onBind(
        intent: Intent?
    ): IBinder? = null


    // =========================================================
    // AREA SELECTION VIEW
    // =========================================================

}
