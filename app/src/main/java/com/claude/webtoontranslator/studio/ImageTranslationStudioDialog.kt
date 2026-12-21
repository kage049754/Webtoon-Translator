package com.claude.webtoontranslator.studio

import android.graphics.Bitmap
import android.graphics.Rect
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.claude.webtoontranslator.ocr.OfflineLanguageCatalog
import com.claude.webtoontranslator.ocr.TextRecognitionManager
import com.claude.webtoontranslator.ocr.OcrBitmapRect
import com.claude.webtoontranslator.ocr.OcrBitmapScalePolicy
import com.claude.webtoontranslator.ocr.TranslationManager
import com.claude.webtoontranslator.util.SettingsDataStore
import com.google.mlkit.nl.translate.TranslateLanguage
import com.claude.webtoontranslator.util.InFlightResourceRetainer
import com.claude.webtoontranslator.util.withLease
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference
import java.util.Locale

@Composable
internal fun StudioStatusMessage(message: String) {
    Text(
        text = message,
        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
        fontSize = 12.sp,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}

private data class StudioTranslation(
    val sourceText: String,
    val translatedText: String?,
    val bounds: Rect,
    val rawTranslatedText: String? = translatedText,
    val sourceLanguage: String? = null,
    val sourceLanguageIsManual: Boolean = false
)

/**
 * Single-image, in-memory translation session. Closing this dialog releases
 * the preview bitmap and ML Kit clients. It deliberately has no save/history
 * or upload path; this first studio version uses installed offline models only.
 */
private fun languageDisplayName(code: String?): String? = code?.let {
    Locale.forLanguageTag(it).getDisplayLanguage(Locale.getDefault())
        .takeIf(String::isNotBlank)
}

@Composable
fun ImageTranslationStudioDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val settingsDataStore = remember(context) { SettingsDataStore(context) }
    val performanceMode by settingsDataStore.performanceMode.collectAsState(initial = "fast")
    val scope = rememberCoroutineScope()
    val recognizer = remember { TextRecognitionManager() }
    val translator = remember { TranslationManager() }
    val sourceLanguageChoices = remember {
        OfflineLanguageCatalog.sourceLanguageCodes(
            availableLanguageCodes = TranslateLanguage.getAllLanguages(),
            targetLanguageCode = TranslateLanguage.ENGLISH
        )
    }

    var selectedSourceLanguage by remember { mutableStateOf("auto") }
    var sourceLanguageMenuExpanded by remember { mutableStateOf(false) }
    val sourceLanguageOverride = selectedSourceLanguage.takeIf { it != "auto" }

    var image by remember { mutableStateOf<Bitmap?>(null) }
    var previewTransform by remember(image) {
        mutableStateOf(ImagePreviewTransformPolicy.reset())
    }
    var previewViewport by remember(image) { mutableStateOf(IntSize.Zero) }
    var cropMode by remember(image) { mutableStateOf(false) }
    var cropStart by remember(image) { mutableStateOf<Offset?>(null) }
    var cropEnd by remember(image) { mutableStateOf<Offset?>(null) }
    var translations by remember { mutableStateOf<List<StudioTranslation>>(emptyList()) }
    var termOverrides by remember { mutableStateOf<List<SessionTermOverride>>(emptyList()) }
    var translatedTermInput by remember { mutableStateOf("") }
    var preferredWordingInput by remember { mutableStateOf("") }
    var isBusy by remember { mutableStateOf(false) }
    var statusMessage by remember { mutableStateOf("Choose a comic page to begin.") }
    var activeJob by remember { mutableStateOf<Job?>(null) }
    val latestActiveJob by rememberUpdatedState(activeJob)

    // Session ownership, OCR work, and Compose rendering each hold an explicit
    // lease. Replaced or discarded pages are recycled only after the final lease.
    val bitmapRetainer = remember {
        InFlightResourceRetainer<Bitmap>(
            closeResource = { bitmap ->
                if (!bitmap.isRecycled) bitmap.recycle()
            },
            rememberClosedResources = false
        )
    }
    val sessionLock = remember { Any() }
    val sessionClosed = remember { AtomicBoolean(false) }
    val pendingImports = remember { mutableSetOf<Bitmap>() }
    val pendingBitmap = remember { AtomicReference<Bitmap?>(null) }
    val sessionImage = remember { AtomicReference<Bitmap?>(null) }

    fun retireOwnedBitmap(bitmap: Bitmap) {
        bitmapRetainer.retire(bitmap)
        bitmapRetainer.release(bitmap)
    }

    fun discardPendingImport() {
        val bitmap = pendingBitmap.getAndSet(null) ?: return
        synchronized(sessionLock) {
            if (pendingImports.remove(bitmap)) {
                retireOwnedBitmap(bitmap)
            }
        }
    }

    fun registerPendingBitmap(bitmap: Bitmap) {
        synchronized(sessionLock) {
            if (sessionClosed.get()) {
                if (!bitmap.isRecycled) bitmap.recycle()
            } else {
                bitmapRetainer.acquire(bitmap)
                pendingImports.add(bitmap)
                pendingBitmap.set(bitmap)
            }
        }
    }

    fun acceptPendingBitmap(bitmap: Bitmap): Boolean = synchronized(sessionLock) {
        val wasPending = pendingImports.remove(bitmap)
        pendingBitmap.compareAndSet(bitmap, null)
        if (!wasPending || sessionClosed.get()) {
            if (wasPending) retireOwnedBitmap(bitmap)
            false
        } else {
            val previous = sessionImage.getAndSet(bitmap)
            image = bitmap
            previous?.let(::retireOwnedBitmap)
            true
        }
    }

    fun refreshDisplayedTranslations(overrides: List<SessionTermOverride>) {
        translations = translations.map { item ->
            item.copy(
                translatedText = SessionTerminologyPolicy.apply(
                    item.rawTranslatedText,
                    overrides
                )
            )
        }
    }

    fun addTermOverride() {
        val term = translatedTermInput.trim()
        val preferred = preferredWordingInput.trim()
        if (term.isBlank() || preferred.isBlank()) return

        val nextOverride = SessionTermOverride(term, preferred)
        val updated = termOverrides.filterNot {
            it.translatedTerm.equals(term, ignoreCase = true)
        } + nextOverride

        termOverrides = updated
        refreshDisplayedTranslations(updated)
        translatedTermInput = ""
        preferredWordingInput = ""
        statusMessage = "Preferred wording added. It applies only in this temporary session."
    }

    fun removeTermOverride(override: SessionTermOverride) {
        val updated = termOverrides.filterNot { it == override }
        termOverrides = updated
        refreshDisplayedTranslations(updated)
        statusMessage = "Preferred wording removed. The original model translation is restored."
    }

    fun retranslateBubble(index: Int, sourceText: String) {
        if (isBusy || sourceText.isBlank()) return
        activeJob?.cancel()
        activeJob = scope.launch {
            isBusy = true
            statusMessage = "Re-translating bubble ${index + 1} with installed offline models…"
            try {
                val sourceLanguageHint = translations.getOrNull(index)?.sourceLanguage
                val result = withContext(Dispatchers.Default) {
                    translator.detectAndTranslate(
                        sourceText,
                        sourceLanguageHint,
                        sourceLanguageOverride
                    )
                }
                translations = translations.mapIndexed { itemIndex, item ->
                    if (itemIndex == index && item.sourceText == sourceText) {
                        item.copy(
                            rawTranslatedText = result?.translatedText,
                            translatedText = SessionTerminologyPolicy.apply(
                                result?.translatedText,
                                termOverrides
                            ),
                            sourceLanguage = result?.sourceLanguage ?: sourceLanguageOverride ?: item.sourceLanguage,
                            sourceLanguageIsManual = sourceLanguageOverride != null
                        )
                    } else {
                        item
                    }
                }
                statusMessage = if (result?.translatedText.isNullOrBlank()) {
                    "No installed offline model could translate that correction. Check installed language models."
                } else {
                    "Bubble ${index + 1} was re-translated. Changes remain in this temporary session."
                }
            } catch (cancelled: CancellationException) {
                if (!sessionClosed.get()) statusMessage = "Bubble re-translation cancelled."
                throw cancelled
            } catch (_: Exception) {
                statusMessage = "The correction could not be translated. Try again."
            } finally {
                isBusy = false
                activeJob = null
            }
        }
    }

    fun retranslatePage(sourceOverride: String?) {
        if (isBusy || translations.isEmpty()) return
        val currentItems = translations
        activeJob?.cancel()
        activeJob = scope.launch {
            isBusy = true
            val selectedLabel = languageDisplayName(sourceOverride) ?: sourceOverride
            statusMessage = if (sourceOverride == null) {
                "Re-detecting the page language and translating all bubbles…"
            } else {
                "Using $selectedLabel as the source language for this session…"
            }
            try {
                val pageLanguageHint = sourceOverride ?: withContext(Dispatchers.Default) {
                    translator.detectSourceLanguage(currentItems.map { it.sourceText })
                }
                val updated = withContext(Dispatchers.Default) {
                    coroutineScope {
                        currentItems.map { item ->
                            async {
                                val result = translator.detectAndTranslate(
                                    text = item.sourceText,
                                    sourceLanguageHint = pageLanguageHint,
                                    sourceLanguageOverride = sourceOverride
                                )
                                item.copy(
                                    rawTranslatedText = result?.translatedText,
                                    translatedText = SessionTerminologyPolicy.apply(
                                        result?.translatedText,
                                        termOverrides
                                    ),
                                    sourceLanguage = result?.sourceLanguage
                                        ?: sourceOverride
                                        ?: pageLanguageHint,
                                    sourceLanguageIsManual = sourceOverride != null
                                )
                            }
                        }.awaitAll()
                    }
                }
                translations = updated
                statusMessage = when {
                    updated.any { !it.translatedText.isNullOrBlank() } && sourceOverride != null ->
                        "Re-translated with $selectedLabel. This choice applies only until this session closes."
                    updated.any { !it.translatedText.isNullOrBlank() } ->
                        "Re-detected the source language and translated the page."
                    sourceOverride != null ->
                        "Selected $selectedLabel, but its offline model is not installed or did not return a translation. Install the model in Settings."
                    pageLanguageHint != null ->
                        "Detected ${languageDisplayName(pageLanguageHint) ?: pageLanguageHint}, but no usable offline translation was produced."
                    else ->
                        "The source language is still uncertain. Select a source language manually or review the recognized text."
                }
            } catch (cancelled: CancellationException) {
                if (!sessionClosed.get()) statusMessage = "Page translation cancelled."
                throw cancelled
            } catch (_: OutOfMemoryError) {
                statusMessage = "Not enough memory to re-translate the page. Try a smaller crop."
            } catch (_: Exception) {
                statusMessage = "The page could not be re-translated. Try again."
            } finally {
                isBusy = false
                activeJob = null
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            sessionClosed.set(true)
            latestActiveJob?.cancel()
            synchronized(sessionLock) {
                pendingImports.toList().forEach(::retireOwnedBitmap)
                pendingImports.clear()
                pendingBitmap.set(null)
                sessionImage.getAndSet(null)?.let(::retireOwnedBitmap)
            }
            runCatching { recognizer.close() }
            runCatching { translator.close() }
        }
    }

    // Compose can still draw the old page until the image-change composition
    // is committed, so rendering owns a separate short-lived bitmap lease.
    DisposableEffect(image) {
        val renderedBitmap = image
        renderedBitmap?.let(bitmapRetainer::acquire)
        onDispose {
            renderedBitmap?.let(bitmapRetainer::release)
        }
    }

    val picker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null && !isBusy) {
            activeJob?.cancel()
            activeJob = scope.launch {
                isBusy = true
                statusMessage = "Importing image into this temporary session…"
                try {
                    val decoded = ImageSessionImporter.decode(
                        context = context,
                        uri = uri,
                        performanceMode = performanceMode,
                        onDecoded = ::registerPendingBitmap
                    )
                    currentCoroutineContext().ensureActive()
                    if (!acceptPendingBitmap(decoded)) return@launch
                    translations = emptyList()
                    statusMessage = "Image ready. Nothing has been saved."
                } catch (cancelled: CancellationException) {
                    discardPendingImport()
                    if (!sessionClosed.get()) statusMessage = "Image import cancelled."
                    throw cancelled
                } catch (_: Exception) {
                    discardPendingImport()
                    statusMessage = "The image could not be opened. Choose another image."
                } finally {
                    isBusy = false
                    activeJob = null
                }
            }
        }
    }

    Dialog(
        onDismissRequest = {
            if (!isBusy) onDismiss()
        },
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnBackPress = !isBusy,
            dismissOnClickOutside = !isBusy
        )
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.96f)
                .fillMaxHeight(0.92f),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            "Image Translation Studio",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            "One page · temporary session · ${if (performanceMode == "fast") "Fast OCR" else "Full OCR"}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Text(
                        "SESSION ONLY",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                HorizontalDivider()

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        "Imported pages and translations stay in memory while this studio is open. Closing it discards the session; no gallery copy or history is created.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Source language", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                            Text(
                                "Auto-detect or override for this temporary session",
                                fontSize = 10.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Box {
                            OutlinedButton(
                                onClick = { sourceLanguageMenuExpanded = true },
                                enabled = !isBusy
                            ) {
                                Text(
                                    if (sourceLanguageOverride == null) "Auto-detect"
                                    else languageDisplayName(sourceLanguageOverride) ?: sourceLanguageOverride
                                )
                            }
                            DropdownMenu(
                                expanded = sourceLanguageMenuExpanded,
                                onDismissRequest = { sourceLanguageMenuExpanded = false }
                            ) {
                                DropdownMenuItem(
                                    text = { Text("Auto-detect") },
                                    onClick = {
                                        sourceLanguageMenuExpanded = false
                                        selectedSourceLanguage = "auto"
                                        if (translations.isNotEmpty()) retranslatePage(null)
                                        else statusMessage = "Automatic source-language detection selected."
                                    }
                                )
                                sourceLanguageChoices.forEach { code ->
                                    DropdownMenuItem(
                                        text = { Text(languageDisplayName(code) ?: code) },
                                        onClick = {
                                            sourceLanguageMenuExpanded = false
                                            selectedSourceLanguage = code
                                            if (translations.isNotEmpty()) retranslatePage(code)
                                            else statusMessage = "${languageDisplayName(code) ?: code} selected for this temporary session."
                                        }
                                    )
                                }
                            }
                        }
                    }

                    val currentImage = image
                    if (currentImage == null) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(220.dp)
                                .background(
                                    MaterialTheme.colorScheme.surfaceVariant,
                                    RoundedCornerShape(18.dp)
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    "No page selected",
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    "Choose one image from your device.",
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontSize = 12.sp
                                )
                            }
                        }
                    } else {
                        BoxWithConstraints(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(320.dp)
                                .background(
                                    MaterialTheme.colorScheme.surfaceVariant,
                                    RoundedCornerShape(18.dp)
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            val fitted = ImagePreviewLayoutPolicy.fit(
                                imageWidthPixels = currentImage.width,
                                imageHeightPixels = currentImage.height,
                                availableWidthDp = maxWidth.value,
                                availableHeightDp = maxHeight.value
                            )
                            Box(
                                modifier = Modifier
                                    .width(fitted.widthDp.dp)
                                    .height(fitted.heightDp.dp)
                                    .clipToBounds()
                                    .onSizeChanged { previewViewport = IntSize(it.width, it.height) }
                                    .pointerInput(currentImage, cropMode) {
                                        if (!cropMode) {
                                            detectTransformGestures { _, pan, zoom, _ ->
                                                previewTransform = ImagePreviewTransformPolicy.applyGesture(
                                                    current = previewTransform,
                                                    panX = pan.x,
                                                    panY = pan.y,
                                                    zoomFactor = zoom,
                                                    viewportWidthPx = previewViewport.width,
                                                    viewportHeightPx = previewViewport.height
                                                )
                                            }
                                        }
                                    }
                                    .graphicsLayer {
                                        scaleX = previewTransform.scale
                                        scaleY = previewTransform.scale
                                        translationX = previewTransform.translationX
                                        translationY = previewTransform.translationY
                                    }
                            ) {
                                Image(
                                    bitmap = currentImage.asImageBitmap(),
                                    contentDescription = "Selected comic page with translated text overlays",
                                    modifier = Modifier.fillMaxSize(),
                                    contentScale = ContentScale.FillBounds
                                )
                                translations.forEach { item ->
                                    val translated = item.translatedText
                                    if (!translated.isNullOrBlank()) {
                                        val overlay = ImagePreviewLayoutPolicy.mapBounds(
                                            left = item.bounds.left,
                                            top = item.bounds.top,
                                            right = item.bounds.right,
                                            bottom = item.bounds.bottom,
                                            imageWidthPixels = currentImage.width,
                                            imageHeightPixels = currentImage.height,
                                            dpPerPixel = fitted.dpPerPixel
                                        )
                                        if (overlay != null) {
                                            Box(
                                                modifier = Modifier
                                                    .offset(
                                                        x = overlay.leftDp.dp,
                                                        y = overlay.topDp.dp
                                                    )
                                                    .width(overlay.widthDp.dp)
                                                    .height(overlay.heightDp.dp)
                                                    .clip(RoundedCornerShape(3.dp))
                                                    .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.92f))
                                                    .padding(horizontal = 2.dp, vertical = 1.dp),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Text(
                                                    translated,
                                                    color = MaterialTheme.colorScheme.onSurface,
                                                    fontSize = (overlay.heightDp * 0.48f).coerceIn(7f, 16f).sp,
                                                    lineHeight = (overlay.heightDp * 0.56f).coerceIn(8f, 18f).sp,
                                                    textAlign = TextAlign.Center,
                                                    maxLines = 3
                                                )
                                            }
                                        }
                                    }
                                }

                                val cropSelectionColor = MaterialTheme.colorScheme.primary
                                Canvas(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .then(
                                            if (cropMode && !isBusy) {
                                                Modifier.pointerInput(currentImage) {
                                                    detectDragGestures(
                                                        onDragStart = { point ->
                                                            cropStart = point
                                                            cropEnd = point
                                                        },
                                                        onDrag = { change, _ ->
                                                            cropEnd = change.position
                                                            change.consume()
                                                        },
                                                        onDragCancel = {
                                                            cropStart = null
                                                            cropEnd = null
                                                        }
                                                    )
                                                }
                                            } else {
                                                Modifier
                                            }
                                        )
                                ) {
                                    val start = cropStart
                                    val end = cropEnd
                                    if (cropMode && start != null && end != null) {
                                        val left = minOf(start.x, end.x)
                                        val top = minOf(start.y, end.y)
                                        val right = maxOf(start.x, end.x)
                                        val bottom = maxOf(start.y, end.y)
                                        val selected = Size(
                                            width = (right - left).coerceAtLeast(0f),
                                            height = (bottom - top).coerceAtLeast(0f)
                                        )
                                        if (selected.width > 0f && selected.height > 0f) {
                                            drawRect(
                                                color = cropSelectionColor.copy(alpha = 0.16f),
                                                topLeft = Offset(left, top),
                                                size = selected
                                            )
                                            drawRect(
                                                color = cropSelectionColor,
                                                topLeft = Offset(left, top),
                                                size = selected,
                                                style = Stroke(width = 3.dp.toPx())
                                            )
                                        }
                                    }
                                }
                            }
                        }
                        Text(
                            "Preview: ${currentImage.width} × ${currentImage.height} pixels · translated text is overlaid in memory",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 11.sp
                        )

                        if (!cropMode) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                TextButton(
                                    onClick = {
                                        previewTransform = ImagePreviewTransformPolicy.zoomBy(
                                            previewTransform, 0.8f,
                                            previewViewport.width, previewViewport.height
                                        )
                                    },
                                    enabled = previewTransform.scale > ImagePreviewTransformPolicy.MIN_SCALE
                                ) { Text("Zoom out") }
                                Text(
                                    "${(previewTransform.scale * 100f).toInt()}%",
                                    style = MaterialTheme.typography.labelMedium
                                )
                                TextButton(
                                    onClick = {
                                        previewTransform = ImagePreviewTransformPolicy.zoomBy(
                                            previewTransform, 1.25f,
                                            previewViewport.width, previewViewport.height
                                        )
                                    },
                                    enabled = previewTransform.scale < ImagePreviewTransformPolicy.MAX_SCALE
                                ) { Text("Zoom in") }
                                TextButton(
                                    onClick = {
                                        previewTransform = ImagePreviewTransformPolicy.reset()
                                    },
                                    enabled = previewTransform != ImagePreviewTransformPolicy.reset()
                                ) { Text("Reset") }
                                TextButton(
                                    onClick = {
                                        previewTransform = ImagePreviewTransformPolicy.reset()
                                        cropStart = null
                                        cropEnd = null
                                        cropMode = true
                                        statusMessage = "Drag over the page to choose the area to keep."
                                    }
                                ) { Text("Crop") }
                            }
                        } else {
                            val cropBounds = if (cropStart != null && cropEnd != null) {
                                ImageCropSelectionPolicy.mapPreviewSelection(
                                    startX = cropStart!!.x,
                                    startY = cropStart!!.y,
                                    endX = cropEnd!!.x,
                                    endY = cropEnd!!.y,
                                    viewportWidthPx = previewViewport.width,
                                    viewportHeightPx = previewViewport.height,
                                    imageWidthPixels = currentImage.width,
                                    imageHeightPixels = currentImage.height
                                )
                            } else null

                            Text(
                                "Drag across the page to select a crop. The selection stays inside the original image.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        cropMode = false
                                        cropStart = null
                                        cropEnd = null
                                    },
                                    modifier = Modifier.weight(1f),
                                    enabled = !isBusy
                                ) { Text("Cancel crop") }
                                Button(
                                    onClick = {
                                        val bounds = cropBounds ?: return@Button
                                        val source = currentImage
                                        activeJob?.cancel()
                                        activeJob = scope.launch {
                                            isBusy = true
                                            statusMessage = "Cropping in memory…"
                                            try {
                                                val croppedBitmap = bitmapRetainer.withLease(source) {
                                                    withContext(Dispatchers.Default) {
                                                        val created = Bitmap.createBitmap(
                                                            source,
                                                            bounds.left,
                                                            bounds.top,
                                                            bounds.width,
                                                            bounds.height
                                                        )
                                                        val output = if (created === source) {
                                                            source.copy(Bitmap.Config.ARGB_8888, false)
                                                                ?: throw IllegalStateException("Crop bitmap could not be copied")
                                                        } else {
                                                            created
                                                        }
                                                        try {
                                                            currentCoroutineContext().ensureActive()
                                                            registerPendingBitmap(output)
                                                        } catch (cancelled: CancellationException) {
                                                            if (!output.isRecycled) output.recycle()
                                                            throw cancelled
                                                        } catch (failure: Exception) {
                                                            if (!output.isRecycled) output.recycle()
                                                            throw failure
                                                        }
                                                        output
                                                    }
                                                }
                                                currentCoroutineContext().ensureActive()
                                                if (!acceptPendingBitmap(croppedBitmap)) return@launch
                                                translations = emptyList()
                                                previewTransform = ImagePreviewTransformPolicy.reset()
                                                cropMode = false
                                                cropStart = null
                                                cropEnd = null
                                                statusMessage = "Crop applied. Run OCR again to translate the selected area."
                                            } catch (cancelled: CancellationException) {
                                                discardPendingImport()
                                                if (!sessionClosed.get()) statusMessage = "Cropping cancelled."
                                                throw cancelled
                                            } catch (memoryFailure: OutOfMemoryError) {
                                                discardPendingImport()
                                                statusMessage = "There is not enough memory for this crop. Select a smaller area."
                                            } catch (_: Exception) {
                                                discardPendingImport()
                                                statusMessage = "The crop could not be applied. Try another selection."
                                            } finally {
                                                isBusy = false
                                                activeJob = null
                                            }
                                        }
                                    },
                                    modifier = Modifier.weight(1f),
                                    enabled = cropBounds != null && !isBusy
                                ) { Text("Apply crop") }
                            }
                        }

                        if (translations.isNotEmpty()) {
                            HorizontalDivider()
                            Text(
                                "Translation results",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            translations.forEachIndexed { index, item ->
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(
                                            MaterialTheme.colorScheme.surfaceVariant,
                                            RoundedCornerShape(12.dp)
                                        )
                                        .padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Text(
                                        "Bubble ${index + 1}",
                                        fontSize = 10.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        when {
                                            item.sourceLanguageIsManual && item.sourceLanguage != null ->
                                                "Selected source language · ${languageDisplayName(item.sourceLanguage) ?: item.sourceLanguage}"
                                            item.sourceLanguage != null ->
                                                "Detected language · ${languageDisplayName(item.sourceLanguage) ?: item.sourceLanguage}"
                                            else -> "Language not confidently identified"
                                        },
                                        fontSize = 11.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    OutlinedTextField(
                                        value = item.sourceText,
                                        onValueChange = { editedText ->
                                            translations = translations.mapIndexed { itemIndex, current ->
                                                if (itemIndex == index) {
                                                    current.copy(
                                                        sourceText = editedText,
                                                        translatedText = null,
                                                        rawTranslatedText = null
                                                    )
                                                } else {
                                                    current
                                                }
                                            }
                                        },
                                        label = { Text("Recognized text (editable)") },
                                        modifier = Modifier.fillMaxWidth(),
                                        enabled = !isBusy,
                                        minLines = 1,
                                        maxLines = 4
                                    )
                                    Text(
                                        item.translatedText ?: "No translation yet. Edit the recognized text and translate it again.",
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (item.translatedText == null) {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        } else {
                                            MaterialTheme.colorScheme.primary
                                        }
                                    )
                                    TextButton(
                                        onClick = { retranslateBubble(index, item.sourceText) },
                                        enabled = !isBusy && item.sourceText.isNotBlank()
                                    ) {
                                        Text("Re-translate bubble")
                                    }
                                }
                            }
                        }

                        HorizontalDivider()
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(
                                    MaterialTheme.colorScheme.surfaceVariant,
                                    RoundedCornerShape(14.dp)
                                )
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                "Preferred wording · this session",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                "Replace a phrase in translated output with your preferred wording. These overrides are temporary and are discarded when the studio closes.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            OutlinedTextField(
                                value = translatedTermInput,
                                onValueChange = { translatedTermInput = it },
                                modifier = Modifier.fillMaxWidth(),
                                label = { Text("Term in translated text") },
                                enabled = !isBusy,
                                singleLine = true
                            )
                            OutlinedTextField(
                                value = preferredWordingInput,
                                onValueChange = { preferredWordingInput = it },
                                modifier = Modifier.fillMaxWidth(),
                                label = { Text("Preferred wording") },
                                enabled = !isBusy,
                                singleLine = true
                            )
                            Button(
                                onClick = ::addTermOverride,
                                enabled = !isBusy &&
                                    translatedTermInput.isNotBlank() &&
                                    preferredWordingInput.isNotBlank(),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Add preferred wording")
                            }
                            termOverrides.forEach { override ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            override.translatedTerm,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.Medium
                                        )
                                        Text(
                                            "→ ${override.preferredWording}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                    TextButton(
                                        onClick = { removeTermOverride(override) },
                                        enabled = !isBusy
                                    ) {
                                        Text("Remove")
                                    }
                                }
                            }
                        }
                    }

                    StudioStatusMessage(statusMessage)
                }

                if (isBusy) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                        Spacer(Modifier.width(10.dp))
                        Text("Processing in memory…", fontSize = 12.sp)
                        TextButton(onClick = { activeJob?.cancel() }) {
                            Text("Cancel")
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            picker.launch(
                                PickVisualMediaRequest(
                                    ActivityResultContracts.PickVisualMedia.ImageOnly
                                )
                            )
                        },
                        enabled = !isBusy,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(if (image == null) "Choose Image" else "Replace")
                    }
                    Button(
                        onClick = {
                            val currentImage = image ?: return@Button
                            activeJob?.cancel()
                            activeJob = scope.launch {
                                isBusy = true
                                statusMessage = "Reading text and translating with installed offline models…"
                                try {
                                    val blocks = bitmapRetainer.withLease(currentImage) {
                                        withContext(Dispatchers.Default) {
                                            val mapping = OcrBitmapScalePolicy.forDimensions(
                                                currentImage.width,
                                                currentImage.height,
                                                performanceMode
                                            )
                                            val ocrBitmap = mapping?.let {
                                                Bitmap.createScaledBitmap(
                                                    currentImage,
                                                    it.targetWidth,
                                                    it.targetHeight,
                                                    true
                                                )
                                            } ?: currentImage
                                            try {
                                                val recognized = recognizer.recognize(
                                                    ocrBitmap,
                                                    performanceMode = performanceMode
                                                )
                                                mapping?.let { scale ->
                                                    recognized.map { block ->
                                                        val bounds = scale.restore(
                                                            OcrBitmapRect(
                                                                block.boundingBox.left,
                                                                block.boundingBox.top,
                                                                block.boundingBox.right,
                                                                block.boundingBox.bottom
                                                            )
                                                        )
                                                        block.copy(
                                                            boundingBox = Rect(
                                                                bounds.left,
                                                                bounds.top,
                                                                bounds.right,
                                                                bounds.bottom
                                                            )
                                                        )
                                                    }
                                                } ?: recognized
                                            } finally {
                                                if (ocrBitmap !== currentImage && !ocrBitmap.isRecycled) {
                                                    ocrBitmap.recycle()
                                                }
                                            }
                                        }
                                    }
                                    if (blocks.isEmpty()) {
                                        translations = emptyList()
                                        statusMessage = "No readable text was detected in this image."
                                    } else {
                                        val pageLanguageHint = sourceLanguageOverride ?: withContext(Dispatchers.Default) {
                                            translator.detectSourceLanguage(blocks.map { it.text })
                                        }
                                        // Fan out the independent bubbles, while TranslationManager's
                                        // two-slot gate bounds native ML Kit work on lower-memory devices.
                                        // awaitAll preserves OCR order and shares page context for short lines.
                                        val results = withContext(Dispatchers.Default) {
                                            coroutineScope {
                                                blocks.map { block ->
                                                    async {
                                                        val translated = translator.detectAndTranslate(
                                                            block.text,
                                                            pageLanguageHint,
                                                            sourceLanguageOverride
                                                        )
                                                        StudioTranslation(
                                                            sourceText = block.text,
                                                            translatedText = SessionTerminologyPolicy.apply(
                                                                translated?.translatedText,
                                                                termOverrides
                                                            ),
                                                            bounds = Rect(block.boundingBox),
                                                            rawTranslatedText = translated?.translatedText,
                                                            sourceLanguage = translated?.sourceLanguage
                                                                ?: sourceLanguageOverride
                                                                ?: pageLanguageHint,
                                                            sourceLanguageIsManual = sourceLanguageOverride != null
                                                        )
                                                    }
                                                }.awaitAll()
                                            }
                                        }
                                        translations = results
                                        statusMessage = when {
                                            results.any { it.translatedText != null } && sourceLanguageOverride != null ->
                                                "Translated using ${languageDisplayName(sourceLanguageOverride) ?: sourceLanguageOverride} and installed on-device models. The override is session-only."
                                            results.any { it.translatedText != null } ->
                                                "Translated using installed on-device models. No content was uploaded."
                                            sourceLanguageOverride != null ->
                                                "Selected ${languageDisplayName(sourceLanguageOverride) ?: sourceLanguageOverride}, but no installed offline model translated the text. Install that source-language model in Settings."
                                            pageLanguageHint == "en" ->
                                                "The page appears to be English already. Review the recognized text below if that detection looks wrong."
                                            pageLanguageHint != null ->
                                                "Detected ${languageDisplayName(pageLanguageHint) ?: pageLanguageHint}, but no installed offline model translated the text. Install that source-language model in Settings."
                                            else ->
                                                "Text was detected, but its source language could not be identified confidently. Review the OCR text below; short lines use page context."
                                        }
                                    }
                                } catch (cancelled: CancellationException) {
                                    if (!sessionClosed.get()) {
                                        statusMessage = "Processing cancelled. Your page remains in this temporary session."
                                    }
                                    throw cancelled
                                } catch (_: OutOfMemoryError) {
                                    statusMessage = "The image is too large for available memory. Crop it or use a smaller image."
                                } catch (_: Exception) {
                                    statusMessage = "The image could not be processed. Try another image."
                                } finally {
                                    isBusy = false
                                    activeJob = null
                                }
                            }
                        },
                        enabled = image != null && !isBusy,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Recognize & Translate")
                    }
                }

                OutlinedButton(
                    onClick = onDismiss,
                    enabled = !isBusy,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Close & Discard Session")
                }
            }
        }
    }
}
