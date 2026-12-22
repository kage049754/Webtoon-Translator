package com.claude.webtoontranslator.service

import com.claude.webtoontranslator.ocr.OcrBitmapRect
import com.claude.webtoontranslator.ocr.OcrBitmapScalePolicy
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
import android.hardware.display.DisplayManager
import android.graphics.drawable.GradientDrawable
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.widget.TextView
import android.widget.Toast
import androidx.core.app.NotificationCompat
import com.claude.webtoontranslator.MainActivity
import com.claude.webtoontranslator.R
import com.claude.webtoontranslator.ocr.OnlineTranslationManager
import com.claude.webtoontranslator.ocr.TextBlockResult
import com.claude.webtoontranslator.ocr.TextRecognitionManager
import com.claude.webtoontranslator.ocr.TranslationModePolicy
import com.claude.webtoontranslator.ocr.TranslationManager
import com.claude.webtoontranslator.ocr.GeminiTranslationManager
import com.claude.webtoontranslator.util.SettingsDataStore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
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
        const val EXTRA_ALLOW_ONLINE_TRANSLATION = "extra_allow_online_translation"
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
        SHOWING,
        SELECTING_AREA
    }

    private lateinit var windowManager: WindowManager

    private var mediaProjection: MediaProjection? = null
    private var mediaProjectionCallback: MediaProjection.Callback? = null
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
            Dispatchers.Main + SupervisorJob()
        )

    private var buttonView: TextView? = null
    private var buttonParams: WindowManager.LayoutParams? = null

    private var overlayView: TranslationOverlayView? = null
    private var overlayParams: WindowManager.LayoutParams? = null

    private var areaSelectorView: ScanAreaSelectorView? = null
    private var areaSelectorParams: WindowManager.LayoutParams? = null

    private var state = State.READY
    private var allowOnlineTranslationForSession = false
    private var capturedContentVisible = true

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

    override fun onCreate() {
        super.onCreate()

        windowManager =
            getSystemService(
                WINDOW_SERVICE
            ) as WindowManager

        settingsDataStore =
            SettingsDataStore(this)

        createNotificationChannel()
    }

    override fun onStartCommand(
        intent: Intent?,
        flags: Int,
        startId: Int
    ): Int {

        // startForegroundService() can be called more than once while this service
        // is already active. Do not replace a live MediaProjection or silently
        // change the session's explicit online-translation consent.
        if (
            OverlaySessionStartPolicy.shouldRejectStart(
                hasActiveProjection = mediaProjection != null,
                hasActiveCapture = captureManager != null
            )
        ) {
            Toast.makeText(
                this,
                "IRISORA overlay is already active.",
                Toast.LENGTH_SHORT
            ).show()
            return START_NOT_STICKY
        }

        if (!promoteToForeground(startId)) {
            return START_NOT_STICKY
        }

        allowOnlineTranslationForSession =
            intent?.getBooleanExtra(EXTRA_ALLOW_ONLINE_TRANSLATION, false) == true
        capturedContentVisible = true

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

            val projectionCallback = object : MediaProjection.Callback() {

                override fun onCapturedContentResize(width: Int, height: Int) {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                        captureManager?.updateCapturedContentSize(width, height)
                    }
                }

                override fun onCapturedContentVisibilityChanged(isVisible: Boolean) {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                        capturedContentVisible = isVisible
                        updateTranslationOverlayVisibility()
                    }
                }

                override fun onStop() {
                    // Projection callbacks can race service teardown. Release each
                    // resource independently so one platform exception cannot leave
                    // the overlay or its session state alive.
                    releaseCaptureResources(stopProjection = false)
                    runCatching { clearOverlay() }
                    runCatching { removeAreaSelector() }
                    allowOnlineTranslationForSession = false
                    stopSelf()
                }
            }
            mediaProjectionCallback = projectionCallback
            mediaProjection?.registerCallback(
                projectionCallback,
                Handler(Looper.getMainLooper())
            )

            mediaProjection?.let { projectionInstance ->
                val displayManager = getSystemService(DisplayManager::class.java)
                    ?: throw IllegalStateException("Display manager unavailable")
                val capture = ScreenCaptureManager(
                    context = this@OverlayService,
                    mediaProjection = projectionInstance,
                    displayManager = displayManager
                )

                capture.start()

                captureManager = capture
            }

        } catch (e: Exception) {

            // A projection without a working capture pipeline cannot provide
            // translations. Tear down the partially initialized session instead
            // of falling through into State.READY with a dead capture manager.
            releaseCaptureResources()

            Toast.makeText(
                this,
                "Screen capture setup failed: ${e.message}. Start the overlay again to retry.",
                Toast.LENGTH_LONG
            ).show()

            stopSelf()
            return START_NOT_STICKY
        }

        // Offline language packs are not downloaded automatically at overlay startup.
        // Users must deliberately install a language pack in settings.

       setButtonLabel("🔍")
state = State.READY

        return START_NOT_STICKY
    }

    /**
     * Promote the service before obtaining the MediaProjection token. Android 14+
     * requires this ordering and can reject promotion when the runtime permission,
     * user consent, or foreground-start eligibility is no longer valid.
     */
    private fun promoteToForeground(startId: Int): Boolean {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                startForeground(
                    NOTIFICATION_ID,
                    buildNotification(),
                    foregroundServiceType()
                )
            } else {
                @Suppress("DEPRECATION")
                startForeground(
                    NOTIFICATION_ID,
                    buildNotification()
                )
            }
            true
        } catch (_: Exception) {
            allowOnlineTranslationForSession = false
            Toast.makeText(
                this,
                "IRISORA couldn't start screen capture. Return to the app and try again.",
                Toast.LENGTH_LONG
            ).show()
            // Avoid stopping a newer start request if the service was restarted.
            stopSelfResult(startId)
            false
        }
    }

    /**
     * Idempotently tears down the capture session. Detach the callback before an
     * app-initiated stop so teardown cannot enqueue a redundant onStop callback.
     * A system-initiated onStop still enters this method and releases the same
     * resources without attempting to stop the already-ended projection.
     */
    private fun releaseCaptureResources(stopProjection: Boolean = true) {
        val capture = captureManager
        captureManager = null
        runCatching { capture?.stop() }

        val projection = mediaProjection
        mediaProjection = null
        val callback = mediaProjectionCallback
        mediaProjectionCallback = null
        if (projection != null) {
            if (callback != null) {
                runCatching { projection.unregisterCallback(callback) }
            }
            if (stopProjection) {
                runCatching { projection.stop() }
            }
        }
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
                contentDescription = buttonAccessibilityDescription("🔍")
                isClickable = true
                isFocusable = true

                val background =
                    GradientDrawable().apply {
                        shape =
                            GradientDrawable.OVAL

                        setColor(Color.parseColor("#111111"))
                        setStroke(
                            (2 * resources.displayMetrics.density).toInt().coerceAtLeast(1),
                            Color.WHITE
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

        button.setOnClickListener {
            onButtonTapped()
        }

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
                        button.performClick()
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

    private fun onButtonTapped() {
        when (state) {
            State.START -> {
                state = State.READY
                setButtonLabel("🔍")
            }

            State.READY -> {
                runCaptureAndTranslate()
            }

            State.WORKING, State.SELECTING_AREA -> {
                // Ignore taps while a scan or area selection is active.
            }

            State.SHOWING -> {
                clearOverlay()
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

        setButtonLabel("…")

        serviceScope.launch {

            var fullBitmap: Bitmap? = null
            try {

                /*
                 * Area selection does not need a screen snapshot. Resolve the mode
                 * first so the selector can open without allocating a full-screen
                 * bitmap that would immediately be discarded.
                 */
                val scanMode = settingsDataStore.scanMode.first()
                if (scanMode == "select_area") {
                    state = State.SELECTING_AREA
                    setButtonLabel("▣")
                    showAreaSelector()
                    return@launch
                }

                fullBitmap = capture.captureFrame()

                if (fullBitmap == null) {
                    setButtonLabel("!")
                    state = State.READY
                    return@launch
                }

                val scanData =
                    prepareScanBitmap(
                        fullBitmap,
                        scanMode
                    )

                if (scanData == null) {
                    recycleTemporaryBitmap(fullBitmap)
                    fullBitmap = null

                    state = State.READY
                    setButtonLabel("🔍")

                    Toast.makeText(
                        this@OverlayService,
                        "No saved scan area. Select an area first.",
                        Toast.LENGTH_LONG
                    ).show()

                    return@launch
                }

                processBitmap(
                    scanData.bitmap,
                    scanData.offsetX,
                    scanData.offsetY,
                    fullBitmap
                )
                fullBitmap = null // processBitmap owns and releases both bitmaps.

            } catch (cancelled: CancellationException) {
                // Cancellation can happen while awaiting scan settings after capture.
                // Release the owned frame before propagating cancellation.
                recycleTemporaryBitmap(fullBitmap)
                throw cancelled
            } catch (e: Exception) {
                recycleTemporaryBitmap(fullBitmap)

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

    private suspend fun processBitmap(
        bitmap: Bitmap,
        offsetX: Int,
        offsetY: Int,
        fullBitmap: Bitmap
    ) {
        try {

        // One complete in-memory snapshot per tap. OCR and translation results are
        // not cached between scans or written to persistent storage.
        val performanceMode = settingsDataStore.performanceMode.first()
        val (ocrScaleMapping, blocks) = try {
            withContext(Dispatchers.Default) {
                val mapping = OcrBitmapScalePolicy.forDimensions(
                    bitmap.width,
                    bitmap.height,
                    performanceMode
                )
                val ocrBitmap = mapping?.let {
                    Bitmap.createScaledBitmap(bitmap, it.targetWidth, it.targetHeight, true)
                } ?: bitmap
                try {
                    mapping to textRecognitionManager.recognize(ocrBitmap, performanceMode)
                } finally {
                    if (ocrBitmap !== bitmap) recycleTemporaryBitmap(ocrBitmap)
                }
            }
        } catch (_: OutOfMemoryError) {
            state = State.READY
            setButtonLabel("!")
            Toast.makeText(
                this,
                "Not enough memory to prepare the scan. Try a smaller scan area or Fast mode.",
                Toast.LENGTH_LONG
            ).show()
            return
        }

        /*
         * OCR may use a reduced working bitmap in Fast mode. Restore each box
         * to the original scan-bitmap pixel coordinates before applying the
         * scan-area offset and displaying it over the full-resolution capture.
         */
        val adjustedBlocks =
            blocks.map { block ->

                val originalBounds = ocrScaleMapping?.restore(
                    OcrBitmapRect(
                        block.boundingBox.left,
                        block.boundingBox.top,
                        block.boundingBox.right,
                        block.boundingBox.bottom
                    )
                )
                val adjustedRect = originalBounds?.let { bounds ->
                    Rect(bounds.left, bounds.top, bounds.right, bounds.bottom)
                } ?: Rect(block.boundingBox)

                adjustedRect.offset(offsetX, offsetY)

                TextBlockResult(
                    text = block.text,
                    boundingBox = adjustedRect,
                    confidence = block.confidence
                )
            }

        val requestedMode = settingsDataStore.translationMode.first()
        val mode = TranslationModePolicy.resolve(
            requestedMode,
            allowOnlineTranslationForSession
        )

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
                    targetLang
                )

            } else {

                buildOfflineOverlayItems(
                    adjustedBlocks,
                    fullBitmap
                )
            }

        // Each recognized speech bubble remains a separate positioned overlay item.
        val overlayItems =
            newOverlayItems.distinctBy { it.box.toString() + ":" + it.translatedText }


        if (
            overlayItems.isEmpty()
        ) {

            val statusMessage = OverlayScanStatusPolicy.forScan(
                detectedTextCount = adjustedBlocks.size,
                mode = mode
            )
            setButtonLabel(
                label = statusMessage.label,
                accessibilityDescription = statusMessage.accessibilityDescription
            )
            Toast.makeText(this, statusMessage.explanation, Toast.LENGTH_LONG).show()

            state = State.READY

            return
        }

        showOverlay(
            overlayItems
        )

        setButtonLabel("⏹")

        state = State.SHOWING
        updateTranslationOverlayVisibility()
        } finally {
            recycleTemporaryBitmap(bitmap)
            if (fullBitmap !== bitmap) recycleTemporaryBitmap(fullBitmap)
        }
    }

    private fun recycleTemporaryBitmap(bitmap: Bitmap?) {
        if (bitmap != null && !bitmap.isRecycled) {
            bitmap.recycle()
        }
    }

    // =========================================================
    // AREA SELECTOR
    // =========================================================

    private fun startAreaScan(rect: Rect) {
        state = State.WORKING
        setButtonLabel("…")

        serviceScope.launch {
            var fullBitmap: Bitmap? = null

            try {
                settingsDataStore.saveScanArea(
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

                val frame = captureManager?.captureFrame()
                fullBitmap = frame

                if (frame == null) {
                    state = State.READY
                    setButtonLabel("🔍")
                    return@launch
                }

                val scanData = prepareScanBitmap(
                    frame,
                    "last_selected_area"
                )

                if (scanData == null) {
                    state = State.READY
                    setButtonLabel("🔍")
                    Toast.makeText(
                        this@OverlayService,
                        "The selected scan area is no longer available.",
                        Toast.LENGTH_LONG
                    ).show()
                    return@launch
                }

                // processBitmap takes ownership of both temporary bitmaps.
                processBitmap(
                    scanData.bitmap,
                    scanData.offsetX,
                    scanData.offsetY,
                    frame
                )

                fullBitmap = null
            } catch (cancelled: CancellationException) {
                removeAreaSelector()
                throw cancelled
            } catch (e: Exception) {
                removeAreaSelector()
                state = State.READY
                setButtonLabel("!")
                Toast.makeText(
                    this@OverlayService,
                    "Area scan failed: ${e.message}",
                    Toast.LENGTH_LONG
                ).show()
            } finally {
                recycleTemporaryBitmap(fullBitmap)
            }
        }
    }

    private fun showAreaSelector() {

        removeAreaSelector()

        val selector =
            ScanAreaSelectorView(
                this
            )

        selector.onSelectionComplete = { rect ->
            // Claim the scan state synchronously before launching work. This blocks
            // repeated selector callbacks and taps on the floating button while the
            // selected-area capture is still being prepared.
            if (state == State.SELECTING_AREA) {
                startAreaScan(rect)
            }
        }

        selector.onSelectionCancelled =
            {
                // A late cancel callback must not reset a scan that has already
                // claimed WORKING after a successful selection.
                if (state == State.SELECTING_AREA) {
                    removeAreaSelector()
                    state = State.READY
                    setButtonLabel("🔍")

                    Toast.makeText(
                        this,
                        "Area selection cancelled",
                        Toast.LENGTH_SHORT
                    ).show()
                }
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
        bitmap: Bitmap
    ): List<OverlayItem> {

        val sourceLanguageOverride = settingOrDefault("auto") {
            settingsDataStore.sourceLanguageOverride.first()
        }.takeUnless { it == "auto" }
        // Identify one bounded sample from the whole page. Short dialogue lines
        // inherit this context instead of being guessed independently as English.
        val sourceLanguageHint = sourceLanguageOverride
            ?: translationManager.detectSourceLanguage(blocks.map { it.text })

        // OCR blocks are independent. Translate them concurrently so a page
        // with many bubbles does not wait for each bubble serially.
        return coroutineScope {
            blocks
                .filter { it.text.any(Char::isLetter) }
                .map { block ->
                    async(Dispatchers.Default) {
                        val result =
                            translationManager.detectAndTranslate(
                                block.text,
                                sourceLanguageHint,
                                sourceLanguageOverride
                            )
                                ?: return@async null

                        if (!isUsableTranslation(block.text, result.translatedText)) {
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
        targetLang: String
    ): List<OverlayItem> {

        val sourceLanguageOverride = settingOrDefault("auto") {
            settingsDataStore.sourceLanguageOverride.first()
        }.takeUnless { it == "auto" }
        // Page context is used only for short Latin snippets; clear CJK script
        // evidence still takes priority inside OnlineTranslationManager.
        val sourceLanguageHint = sourceLanguageOverride
            ?: onlineTranslationManager.detectSourceLanguage(blocks.map { it.text })

        val provider = settingOrDefault("mymemory") {
            settingsDataStore.onlineProvider.first()
        }

        if (provider == "gemini") {
            val apiKey = settingOrDefault("") {
                settingsDataStore.geminiApiKey.first()
            }

            val geminiBlocks =
                blocks.mapIndexed { index, block ->
                    GeminiTranslationManager.InputBlock(index, block.text)
                }

            val results =
                geminiTranslationManager.translatePage(
                    apiKey = apiKey,
                    blocks = geminiBlocks,
                    targetLanguage = targetLang,
                    sourceLanguageCode = sourceLanguageOverride
                )

            if (!results.isNullOrEmpty()) {
                val byId = results.associateBy { it.id }
                val overlayItems = mutableListOf<OverlayItem>()

                // Gemini can occasionally return a partial page. Keep every
                // OCR bubble visible and use the free translator only for
                // missing items instead of dropping them.
                for ((index, block) in blocks.withIndex()) {
                    val geminiTranslation = byId[index]?.translatedText
                    val translation =
                        if (isUsableTranslation(block.text, geminiTranslation)) {
                            geminiTranslation
                        } else {
                            onlineTranslationManager
                                .translate(block.text, targetLang, sourceLanguageHint, sourceLanguageOverride)
                                ?.translatedText
                                ?.takeIf { isUsableTranslation(block.text, it) }
                        }

                    if (translation.isNullOrBlank()) continue

                    overlayItems.add(
                        OverlayItem(
                            block.boundingBox,
                            translation,
                            TranslationOverlayView.sampleBackgroundColor(bitmap, block.boundingBox)
                        )
                    )
                }

                if (overlayItems.isNotEmpty()) {
                    return overlayItems
                }
            }
        }

        // Reliable no-key fallback: translate OCR blocks concurrently.
        return coroutineScope {
            blocks
                .filter { it.text.any(Char::isLetter) }
                .map { block ->
                    async(Dispatchers.IO) {
                        val result = onlineTranslationManager.translate(
                            block.text,
                            targetLang,
                            sourceLanguageHint,
                            sourceLanguageOverride
                        )
                            ?: return@async null
                        if (!isUsableTranslation(block.text, result.translatedText)) {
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

    /**
     * Reject obviously corrupted translations.
     *
     * The OCR source may legitimately contain digits or symbols. The important
     * check is the returned translation: when the source contains letters, the
     * replacement must also contain real letters. For non-text source content,
     * only an unchanged value is considered safe.
     */
    private fun isUsableTranslation(sourceText: String, translatedText: String?): Boolean =
        TranslationOverlayQualityPolicy.isUsable(sourceText, translatedText)

    // =========================================================
    // TRANSLATION OVERLAY
    // =========================================================

    private suspend fun <T> settingOrDefault(
        defaultValue: T,
        read: suspend () -> T
    ): T {
        return try {
            read()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            defaultValue
        }
    }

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
            view.overlayOpacity = settingOrDefault(1.0f) { settingsDataStore.opacity.first() }
            view.fontScale = settingOrDefault(1.0f) { settingsDataStore.fontScale.first() }
            view.fontFamily = settingOrDefault("default") { settingsDataStore.fontFamily.first() }
            view.fontStyle = settingOrDefault("normal") { settingsDataStore.fontStyle.first() }
            view.backgroundStyle = settingOrDefault("lens") { settingsDataStore.backgroundStyle.first() }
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
        removeOverlayView()
        state = State.READY
        setButtonLabel("🔍")
        updateTranslationOverlayVisibility()
    }

    private fun updateTranslationOverlayVisibility() {
        val shouldShow = OverlayContentVisibilityPolicy.shouldShowTranslationOverlay(
            isTranslationShowing = state == State.SHOWING,
            capturedContentVisible = capturedContentVisible
        )
        overlayView?.visibility = if (shouldShow) View.VISIBLE else View.GONE
    }

    private fun removeOverlayView() {
        overlayView?.let { view ->
            // Drop translated text and its accessibility description before detaching the view.
            view.items = emptyList()
            view.contentDescription = null

            try {
                windowManager.removeView(view)
            } catch (_: Exception) {
            }
        }

        overlayView = null
        overlayParams = null
    }

    // =========================================================
    // BUTTON LABEL
    // =========================================================

    private fun buttonAccessibilityDescription(label: String): String =
        when (label) {
            "…" -> "IRISORA is translating the current screen"
            "▣" -> "Screen area selection is active"
            "⏹" -> "Clear the current translation"
            "!" -> "Translation failed. Tap to try again"
            "N/A", "EN?" -> "No translatable text was found. Tap to scan again"
            else -> when (state) {
                State.START -> "Start screen translation with IRISORA"
                State.READY -> "Translate current screen with IRISORA"
                State.WORKING -> "IRISORA is translating the current screen"
                State.SHOWING -> "Clear the current translation"
                State.SELECTING_AREA -> "Screen area selection is active"
            }
        }

    private fun setButtonLabel(
        label: String,
        accessibilityDescription: String? = null
    ) {
        buttonView?.let { button ->
            button.text = label
            button.contentDescription = accessibilityDescription
                ?: buttonAccessibilityDescription(label)
            button.sendAccessibilityEvent(AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED)
        }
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
                R.drawable.ic_irisora_notification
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

        // Signal cancellation before releasing clients used by active scan jobs.
        serviceScope.cancel()

        holdCloseHandler.removeCallbacks(closeByHoldRunnable)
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
        releaseCaptureResources()

        // Close each recognizer/provider independently; cleanup of one SDK must
        // not prevent the remaining session resources from being released.
        runCatching { textRecognitionManager.close() }
        runCatching { translationManager.close() }
        runCatching { onlineTranslationManager.close() }
        runCatching { geminiTranslationManager.close() }
        allowOnlineTranslationForSession = false

        super.onDestroy()
    }

    override fun onBind(
        intent: Intent?
    ): IBinder? = null


    // =========================================================
    // AREA SELECTION VIEW
    // =========================================================

    private class ScanAreaSelectorView(
        context: android.content.Context
    ) : View(context) {

        var onSelectionComplete:
                ((Rect) -> Unit)? = null

        var onSelectionCancelled:
                (() -> Unit)? = null

        private val paint =
            Paint(Paint.ANTI_ALIAS_FLAG)

        private val borderPaint =
            Paint(Paint.ANTI_ALIAS_FLAG)

        private var startX = 0f
        private var startY = 0f

        private var currentX = 0f
        private var currentY = 0f

        private var selecting = false

        init {

            setBackgroundColor(
                Color.argb(
                    80,
                    0,
                    0,
                    0
                )
            )

            paint.color =
                Color.argb(
                    70,
                    0,
                    0,
                    0
                )

            borderPaint.color =
                Color.WHITE

            borderPaint.style =
                Paint.Style.STROKE

            borderPaint.strokeWidth = 4f
        }

        override fun onDraw(
            canvas: android.graphics.Canvas
        ) {

            super.onDraw(canvas)

            if (!selecting) {

                paint.color =
                    Color.argb(
                        70,
                        0,
                        0,
                        0
                    )

                canvas.drawRect(
                    0f,
                    0f,
                    width.toFloat(),
                    height.toFloat(),
                    paint
                )

                return
            }

            val left =
                min(
                    startX,
                    currentX
                )

            val top =
                min(
                    startY,
                    currentY
                )

            val right =
                max(
                    startX,
                    currentX
                )

            val bottom =
                max(
                    startY,
                    currentY
                )

            paint.color =
                Color.argb(
                    45,
                    255,
                    255,
                    255
                )

            canvas.drawRect(
                left,
                top,
                right,
                bottom,
                paint
            )

            canvas.drawRect(
                left,
                top,
                right,
                bottom,
                borderPaint
            )
        }

        override fun onTouchEvent(
            event: MotionEvent
        ): Boolean {

            when (event.action) {

                MotionEvent.ACTION_DOWN -> {

                    startX =
                        event.x

                    startY =
                        event.y

                    currentX =
                        event.x

                    currentY =
                        event.y

                    selecting = true

                    invalidate()

                    return true
                }

                MotionEvent.ACTION_MOVE -> {

                    currentX =
                        event.x

                    currentY =
                        event.y

                    invalidate()

                    return true
                }

                MotionEvent.ACTION_UP -> {

                    currentX =
                        event.x

                    currentY =
                        event.y

                    val left =
                        min(
                            startX,
                            currentX
                        ).toInt()

                    val top =
                        min(
                            startY,
                            currentY
                        ).toInt()

                    val right =
                        max(
                            startX,
                            currentX
                        ).toInt()

                    val bottom =
                        max(
                            startY,
                            currentY
                        ).toInt()

                    selecting = false

                    invalidate()

                    if (
                        right - left >= 20 &&
                        bottom - top >= 20
                    ) {

                        onSelectionComplete?.invoke(
                            Rect(
                                left,
                                top,
                                right,
                                bottom
                            )
                        )

                    } else {

                        onSelectionCancelled?.invoke()
                    }

                    return true
                }

                MotionEvent.ACTION_CANCEL -> {

                    selecting = false

                    invalidate()

                    onSelectionCancelled?.invoke()

                    return true
                }
            }

            return true
        }
    }
}
