package com.claude.webtoontranslator.studio

import android.graphics.Bitmap
import android.graphics.Rect
import android.net.Uri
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.intl.LocaleList
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.claude.webtoontranslator.ocr.TextRecognitionManager
import com.claude.webtoontranslator.ocr.OcrBitmapRect
import com.claude.webtoontranslator.ocr.OcrBitmapScalePolicy
import com.claude.webtoontranslator.ocr.TranslationManager
import com.claude.webtoontranslator.service.TranslationOverlayView
import com.claude.webtoontranslator.service.OverlayColorPolicy
import com.claude.webtoontranslator.service.OverlayTextTokenPolicy
import com.claude.webtoontranslator.service.KinsokuLineBreakPolicy
import com.claude.webtoontranslator.service.VerticalTextLayoutPolicy
import com.claude.webtoontranslator.service.VerticalTextRun
import com.claude.webtoontranslator.service.VerticalTextOrientationResolver
import com.claude.webtoontranslator.service.OverlayReplacementBoundsPolicy
import com.claude.webtoontranslator.service.BackgroundPatchPolicy
import com.claude.webtoontranslator.ocr.TextWritingMode
import com.claude.webtoontranslator.util.SettingsDataStore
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
import kotlin.math.roundToInt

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
    val backgroundColor: Int,
    val writingMode: TextWritingMode = TextWritingMode.HORIZONTAL,
    val backgroundConfidence: Float = 1f,
    val backgroundStartColor: Int = backgroundColor,
    val backgroundEndColor: Int = backgroundColor,
    val backgroundHorizontal: Boolean = false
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

@OptIn(ExperimentalTextApi::class)
@Composable
fun ImageTranslationStudioDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val settingsDataStore = remember(context) { SettingsDataStore(context) }
    val performanceMode by settingsDataStore.performanceMode.collectAsState(initial = "fast")
    val sourceLanguageOverride by settingsDataStore.sourceLanguageOverride.collectAsState(initial = "auto")
    val selectedSourceLanguageOverride = sourceLanguageOverride.takeUnless { it == "auto" }
    val scope = rememberCoroutineScope()
    val recognizer = remember { TextRecognitionManager() }
    val translator = remember { TranslationManager() }

    var image by remember { mutableStateOf<Bitmap?>(null) }
    // The URI, ordered page metadata, and selected page exist only for this open dialog.
    var archiveUri by remember { mutableStateOf<Uri?>(null) }
    var archiveIndex by remember { mutableStateOf<ComicArchiveIndex?>(null) }
    var archiveDisplayName by remember { mutableStateOf<String?>(null) }
    var archivePageIndex by remember { mutableStateOf(0) }
    // SAF tree URI, folder path, and child metadata are session-only; no URI grant is persisted.
    var localFolderTreeUri by remember { mutableStateOf<Uri?>(null) }
    var localFolderLocations by remember { mutableStateOf<List<LocalFolderLocation>>(emptyList()) }
    var localFolderEntries by remember { mutableStateOf<List<LocalFolderEntry>>(emptyList()) }
    var localFolderIsTruncated by remember { mutableStateOf(false) }
    var localFolderVisibleCount by remember { mutableStateOf(50) }
    var localFolderPageIndex by remember { mutableStateOf<Int?>(null) }
    var previewTransform by remember(image) {
        mutableStateOf(ImagePreviewTransformPolicy.reset())
    }
    var previewViewport by remember(image) { mutableStateOf(IntSize.Zero) }
    var cropMode by remember(image) { mutableStateOf(false) }
    var cropStart by remember(image) { mutableStateOf<Offset?>(null) }
    var cropEnd by remember(image) { mutableStateOf<Offset?>(null) }
    var translations by remember { mutableStateOf<List<StudioTranslation>>(emptyList()) }
    // Layout controls are session-only and never enter persistent settings.
    var previewFontScale by remember { mutableStateOf(1.0f) }
    var previewLineSpacing by remember { mutableStateOf(1.0f) }
    var previewAlignment by remember { mutableStateOf("center") }
    var previewWritingMode by remember { mutableStateOf("auto") }
    // OCR text, bounds, and translations are retained only while this dialog is open.
    var archiveTranslationsByPage by remember { mutableStateOf<Map<Int, List<StudioTranslation>>>(emptyMap()) }
    var batchProgress by remember { mutableStateOf<EphemeralBatchProgress?>(null) }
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


    fun closeLocalFolder() {
        localFolderTreeUri = null
        localFolderLocations = emptyList()
        localFolderEntries = emptyList()
        localFolderIsTruncated = false
        localFolderVisibleCount = 50
        localFolderPageIndex = null
        statusMessage = "Folder browsing closed. No folder access was retained."
    }

    fun loadLocalFolder(location: LocalFolderLocation, nextPath: List<LocalFolderLocation>) {
        val treeUri = localFolderTreeUri ?: return
        if (isBusy) return
        activeJob?.cancel()
        activeJob = scope.launch {
            isBusy = true
            localFolderLocations = nextPath
            localFolderEntries = emptyList()
            localFolderIsTruncated = false
            localFolderVisibleCount = 50
            localFolderPageIndex = null
            statusMessage = "Reading folder contents in memory…"
            try {
                val listing = LocalFolderSessionImporter.listChildren(
                    context = context,
                    treeUri = treeUri,
                    parentDocumentId = location.documentId
                )
                localFolderEntries = listing.entries
                localFolderIsTruncated = listing.isTruncated
                statusMessage = if (listing.isTruncated) {
                    "Showing the first ${LocalFolderSessionImporter.MAX_CHILD_ENTRIES} provider entries. Open a listed subfolder to narrow the results."
                } else {
                    "Folder opened: ${listing.entries.count { !it.isDirectory }} supported images and ${listing.entries.count { it.isDirectory }} subfolders. Nothing was copied."
                }
            } catch (cancelled: CancellationException) {
                if (!sessionClosed.get()) statusMessage = "Folder listing cancelled."
                throw cancelled
            } catch (_: Exception) {
                statusMessage = "This folder could not be read. Choose another folder or subfolder."
            } finally {
                isBusy = false
                activeJob = null
            }
        }
    }

    fun loadLocalFolderImage(pageIndex: Int) {
        val treeUri = localFolderTreeUri ?: return
        val pages = LocalFolderReaderNavigationPolicy.imageEntries(localFolderEntries)
        val entry = pages.getOrNull(pageIndex) ?: return
        if (isBusy) return

        activeJob?.cancel()
        activeJob = scope.launch {
            isBusy = true
            statusMessage = "Opening page ${pageIndex + 1} of ${pages.size} in memory…"
            try {
                val documentUri = LocalFolderSessionImporter.documentUri(treeUri, entry)
                val decoded = ImageSessionImporter.decode(
                    context = context,
                    uri = documentUri,
                    onDecoded = ::registerPendingBitmap,
                    allowGenericMimeType = true
                )
                currentCoroutineContext().ensureActive()
                if (!acceptPendingBitmap(decoded)) return@launch

                localFolderPageIndex = pageIndex
                archiveUri = null
                archiveIndex = null
                archiveDisplayName = null
                archivePageIndex = 0
                archiveTranslationsByPage = emptyMap()
                translations = emptyList()
                batchProgress = null
                cropMode = false
                cropStart = null
                cropEnd = null
                statusMessage = "Page ${pageIndex + 1} of ${pages.size} ready. The original folder image was not copied or changed."
            } catch (cancelled: CancellationException) {
                discardPendingImport()
                if (!sessionClosed.get()) statusMessage = "Folder page opening cancelled."
                throw cancelled
            } catch (_: OutOfMemoryError) {
                discardPendingImport()
                statusMessage = "This folder image is too large for available memory."
            } catch (_: Exception) {
                discardPendingImport()
                statusMessage = "This folder image could not be opened."
            } finally {
                isBusy = false
                activeJob = null
            }
        }
    }

    fun openLocalFolderEntry(entry: LocalFolderEntry) {
        if (entry.isDirectory) {
            val nextLocation = LocalFolderLocation(entry.documentId, entry.displayName)
            loadLocalFolder(nextLocation, localFolderLocations + nextLocation)
            return
        }

        val pageIndex = LocalFolderReaderNavigationPolicy
            .imageEntries(localFolderEntries)
            .indexOfFirst { it.documentId == entry.documentId }
        if (pageIndex >= 0) loadLocalFolderImage(pageIndex)
    }

    fun loadArchivePage(pageIndex: Int) {
        val uri = archiveUri ?: return
        val pages = archiveIndex?.pages ?: return
        val page = pages.getOrNull(pageIndex) ?: return
        if (isBusy) return

        activeJob?.cancel()
        activeJob = scope.launch {
            isBusy = true
            statusMessage = "Loading page ${pageIndex + 1} of ${pages.size} into memory…"
            try {
                val decoded = ComicArchiveSessionImporter.decodePage(
                    context = context,
                    uri = uri,
                    page = page,
                    onDecoded = ::registerPendingBitmap
                )
                currentCoroutineContext().ensureActive()
                if (!acceptPendingBitmap(decoded)) return@launch
                archivePageIndex = pageIndex
                translations = archiveTranslationsByPage[pageIndex].orEmpty()
                cropMode = false
                cropStart = null
                cropEnd = null
                statusMessage = "Page ${pageIndex + 1} ready. No archive page or translation was saved."
            } catch (cancelled: CancellationException) {
                discardPendingImport()
                if (!sessionClosed.get()) statusMessage = "Archive page loading cancelled."
                throw cancelled
            } catch (failure: OutOfMemoryError) {
                discardPendingImport()
                statusMessage = "This archive page exceeds the available memory. Try a smaller page or device."
            } catch (_: Exception) {
                discardPendingImport()
                statusMessage = "The archive page could not be decoded. The previous page remains available."
            } finally {
                isBusy = false
                activeJob = null
            }
        }
    }

    fun refreshDisplayedTranslations(overrides: List<SessionTermOverride>) {
        fun applyOverrides(items: List<StudioTranslation>): List<StudioTranslation> =
            items.map { item ->
                item.copy(
                    translatedText = SessionTerminologyPolicy.apply(
                        item.rawTranslatedText,
                        overrides
                    )
                )
            }
        translations = applyOverrides(translations)
        archiveTranslationsByPage = archiveTranslationsByPage.mapValues { (_, items) ->
            applyOverrides(items)
        }
    }


    /**
     * Reuses the same offline OCR/translation pipeline for one page. The caller
     * owns the bitmap and must release it before decoding the next archive page.
     */
    suspend fun recognizeAndTranslatePage(sourceImage: Bitmap): Pair<List<StudioTranslation>, String> {
        val blocks = bitmapRetainer.withLease(sourceImage) {
            withContext(Dispatchers.Default) {
                val mapping = OcrBitmapScalePolicy.forDimensions(
                    sourceImage.width,
                    sourceImage.height,
                    performanceMode
                )
                val ocrBitmap = mapping?.let {
                    Bitmap.createScaledBitmap(
                        sourceImage,
                        it.targetWidth,
                        it.targetHeight,
                        true
                    )
                } ?: sourceImage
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
                    if (ocrBitmap !== sourceImage && !ocrBitmap.isRecycled) {
                        ocrBitmap.recycle()
                    }
                }
            }
        }
        currentCoroutineContext().ensureActive()
        if (blocks.isEmpty()) {
            return emptyList<StudioTranslation>() to "No readable text was detected in this page."
        }

        val pageLanguageHint = selectedSourceLanguageOverride
            ?: withContext(Dispatchers.Default) {
                translator.detectSourceLanguage(blocks.map { it.text })
            }
        val results = withContext(Dispatchers.Default) {
            coroutineScope {
                blocks.map { block ->
                    async {
                        val translated = translator.detectAndTranslate(
                            block.text,
                            pageLanguageHint,
                            selectedSourceLanguageOverride
                        )
                        val background = bitmapRetainer.withLease(sourceImage) {
                            TranslationOverlayView.sampleBackground(sourceImage, block.boundingBox)
                        }
                        StudioTranslation(
                            sourceText = block.text,
                            translatedText = SessionTerminologyPolicy.apply(
                                translated?.translatedText,
                                termOverrides
                            ),
                            bounds = Rect(block.boundingBox),
                            rawTranslatedText = translated?.translatedText,
                            sourceLanguage = translated?.sourceLanguage ?: pageLanguageHint,
                            backgroundColor = background.color,
                            writingMode = block.writingMode,
                            backgroundConfidence = background.confidence,
                            backgroundStartColor = background.startColor,
                            backgroundEndColor = background.endColor,
                            backgroundHorizontal = background.horizontal
                        )
                    }
                }.awaitAll()
            }
        }
        val message = when {
            results.any { it.translatedText != null } ->
                "Translated using installed on-device models. No content was uploaded."
            selectedSourceLanguageOverride != null ->
                "Source language set to ${languageDisplayName(selectedSourceLanguageOverride) ?: selectedSourceLanguageOverride}, but its offline model is not installed. Install it in Settings."
            pageLanguageHint == "en" ->
                "The page appears to be English already. Review the recognized text below if that detection looks wrong."
            pageLanguageHint != null ->
                "Detected ${languageDisplayName(pageLanguageHint) ?: pageLanguageHint}, but no installed offline model translated the text. Install that source-language model in Settings."
            else ->
                "Text was detected, but its source language could not be identified confidently. Review the OCR text below; short lines use page context."
        }
        return results to message
    }

    fun clearBatchPageBitmap() {
        image = null
        sessionImage.getAndSet(null)?.let(::retireOwnedBitmap)
    }

    fun translateAllArchivePages() {
        val uri = archiveUri ?: return
        val pages = archiveIndex?.pages ?: return
        if (isBusy || pages.isEmpty()) return

        activeJob?.cancel()
        activeJob = scope.launch {
            isBusy = true
            batchProgress = EphemeralBatchProgressPolicy.create(0, pages.size)
            archiveTranslationsByPage = emptyMap()
            translations = emptyList()
            clearBatchPageBitmap()
            try {
                // Let Compose release its preview lease before the first archive decode.
                withFrameNanos { }
                for ((pageIndex, page) in pages.withIndex()) {
                    currentCoroutineContext().ensureActive()
                    statusMessage = "Translating archive page ${pageIndex + 1} of ${pages.size}…"
                    val decoded = ComicArchiveSessionImporter.decodePage(
                        context = context,
                        uri = uri,
                        page = page,
                        onDecoded = ::registerPendingBitmap
                    )
                    currentCoroutineContext().ensureActive()
                    if (!acceptPendingBitmap(decoded)) {
                        throw CancellationException("Archive session ended during batch translation")
                    }
                    archivePageIndex = pageIndex
                    val (pageResults, pageMessage) = recognizeAndTranslatePage(decoded)
                    currentCoroutineContext().ensureActive()
                    archiveTranslationsByPage = archiveTranslationsByPage + (pageIndex to pageResults)
                    translations = pageResults
                    batchProgress = EphemeralBatchProgressPolicy.create(pageIndex + 1, pages.size)
                    statusMessage = "Page ${pageIndex + 1} of ${pages.size}: $pageMessage"
                    if (pageIndex < pages.lastIndex) {
                        clearBatchPageBitmap()
                        // The previous preview lease is released before the next page is decoded.
                        withFrameNanos { }
                    }
                }
                statusMessage = "Batch complete: ${pages.size} pages translated. Results remain only in this open session."
            } catch (cancelled: CancellationException) {
                discardPendingImport()
                clearBatchPageBitmap()
                translations = emptyList()
                archiveTranslationsByPage = emptyMap()
                if (!sessionClosed.get()) {
                    statusMessage = "Batch cancelled. Partial page results and temporary page data were discarded."
                }
                throw cancelled
            } catch (_: OutOfMemoryError) {
                discardPendingImport()
                clearBatchPageBitmap()
                translations = emptyList()
                archiveTranslationsByPage = emptyMap()
                statusMessage = "Batch stopped because memory was low. Partial results were discarded; try a smaller archive or Fast mode."
            } catch (_: Exception) {
                discardPendingImport()
                clearBatchPageBitmap()
                translations = emptyList()
                archiveTranslationsByPage = emptyMap()
                statusMessage = "Batch stopped before completion. Partial results were discarded; check the archive and try again."
            } finally {
                batchProgress = null
                isBusy = false
                activeJob = null
            }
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
                        selectedSourceLanguageOverride
                    )
                }
                val updatedTranslations = translations.mapIndexed { itemIndex, item ->
                    if (itemIndex == index && item.sourceText == sourceText) {
                        item.copy(
                            rawTranslatedText = result?.translatedText,
                            translatedText = SessionTerminologyPolicy.apply(
                                result?.translatedText,
                                termOverrides
                            ),
                            sourceLanguage = result?.sourceLanguage ?: item.sourceLanguage
                        )
                    } else {
                        item
                    }
                }
                translations = updatedTranslations
                if (archiveIndex != null) {
                    archiveTranslationsByPage = archiveTranslationsByPage +
                        (archivePageIndex to updatedTranslations)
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
                        onDecoded = ::registerPendingBitmap
                    )
                    currentCoroutineContext().ensureActive()
                    if (!acceptPendingBitmap(decoded)) return@launch
                    archiveUri = null
                    archiveIndex = null
                    archiveDisplayName = null
                    archivePageIndex = 0
                    translations = emptyList()
                    archiveTranslationsByPage = emptyMap()
                    closeLocalFolder()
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

    val archivePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null && !isBusy) {
            activeJob?.cancel()
            activeJob = scope.launch {
                isBusy = true
                statusMessage = "Indexing archive metadata in memory…"
                try {
                    val indexed = ComicArchiveSessionImporter.index(context, uri)
                    val firstPage = indexed.index.pages.first()
                    val decoded = ComicArchiveSessionImporter.decodePage(
                        context = context,
                        uri = uri,
                        page = firstPage,
                        onDecoded = ::registerPendingBitmap
                    )
                    currentCoroutineContext().ensureActive()
                    if (!acceptPendingBitmap(decoded)) return@launch
                    archiveUri = uri
                    archiveIndex = indexed.index
                    archiveDisplayName = indexed.displayName
                    archivePageIndex = 0
                    translations = emptyList()
                    archiveTranslationsByPage = emptyMap()
                    closeLocalFolder()
                    cropMode = false
                    cropStart = null
                    cropEnd = null
                    statusMessage = "Archive opened: ${indexed.index.pages.size} pages indexed. Pages remain temporary."
                } catch (cancelled: CancellationException) {
                    discardPendingImport()
                    if (!sessionClosed.get()) statusMessage = "Archive import cancelled."
                    throw cancelled
                } catch (failure: OutOfMemoryError) {
                    discardPendingImport()
                    statusMessage = "The first archive page exceeds available memory."
                } catch (_: Exception) {
                    discardPendingImport()
                    statusMessage = "The archive could not be opened. Choose a valid CBZ/ZIP with supported image pages."
                } finally {
                    isBusy = false
                    activeJob = null
                }
            }
        }
    }


    val folderPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        if (uri != null && !isBusy) {
            activeJob?.cancel()
            activeJob = scope.launch {
                isBusy = true
                statusMessage = "Opening selected folder without retaining storage access…"
                try {
                    val root = LocalFolderSessionImporter.rootLocation(context, uri)
                    localFolderTreeUri = uri
                    localFolderLocations = listOf(root)
                    localFolderEntries = emptyList()
                    localFolderIsTruncated = false
                    localFolderVisibleCount = 50
                    localFolderPageIndex = null
                    val listing = LocalFolderSessionImporter.listChildren(
                        context = context,
                        treeUri = uri,
                        parentDocumentId = root.documentId
                    )
                    localFolderEntries = listing.entries
                    localFolderIsTruncated = listing.isTruncated
                    archiveUri = null
                    archiveIndex = null
                    archiveDisplayName = null
                    archivePageIndex = 0
                    archiveTranslationsByPage = emptyMap()
                    translations = emptyList()
                    cropMode = false
                    cropStart = null
                    cropEnd = null
                    statusMessage = if (listing.isTruncated) {
                        "Showing the first ${LocalFolderSessionImporter.MAX_CHILD_ENTRIES} provider entries. Open a listed subfolder to narrow the results."
                    } else {
                        "Folder opened: ${listing.entries.count { !it.isDirectory }} supported images and ${listing.entries.count { it.isDirectory }} subfolders. Access lasts only while this studio is open."
                    }
                } catch (cancelled: CancellationException) {
                    if (!sessionClosed.get()) statusMessage = "Folder selection cancelled."
                    throw cancelled
                } catch (_: Exception) {
                    statusMessage = "The selected folder could not be opened. Choose another folder."
                } finally {
                    isBusy = false
                    activeJob = null
                }
            }
        }
    }

    val canDismiss = StudioDismissPolicy.canDismiss(isBusy)
    Dialog(
        onDismissRequest = {
            if (canDismiss) onDismiss()
        },
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnBackPress = canDismiss,
            dismissOnClickOutside = canDismiss
        )
    ) {
        Surface(
            modifier = Modifier
                // The studio is a near-full-screen secondary surface. Keep its
                // controls clear of cutouts/system bars and resize above the IME.
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .imePadding()
                // Preserve a readable working width on tablets and desktop-sized windows.
                .widthIn(max = 960.dp)
                .testTag("studio-surface")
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
                            "Image or archive · temporary session · ${if (performanceMode == "fast") "Fast OCR" else "Full OCR"}",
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
                    TextButton(
                        onClick = { if (canDismiss) onDismiss() },
                        enabled = canDismiss,
                        modifier = Modifier.testTag("studio-toolbar-close")
                    ) {
                        Text("Close studio")
                    }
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
                        "Selected images, archive pages, and translations stay in memory while this studio is open. Closing it discards the session; no extraction, gallery copy, or history is created.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )


                    val currentFolder = localFolderLocations.lastOrNull()
                    if (currentFolder != null) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(
                                    MaterialTheme.colorScheme.surfaceVariant,
                                    RoundedCornerShape(14.dp)
                                )
                                .padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    currentFolder.displayName,
                                    modifier = Modifier.weight(1f),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1
                                )
                                if (localFolderLocations.size > 1) {
                                    TextButton(
                                        onClick = {
                                            val parentPath = localFolderLocations.dropLast(1)
                                            loadLocalFolder(parentPath.last(), parentPath)
                                        },
                                        enabled = !isBusy
                                    ) { Text("Up") }
                                }
                                TextButton(
                                    onClick = ::closeLocalFolder,
                                    enabled = !isBusy
                                ) { Text("Close") }
                            }
                            Text(
                                if (localFolderIsTruncated) {
                                    "First ${LocalFolderSessionImporter.MAX_CHILD_ENTRIES} provider entries · open a subfolder to narrow"
                                } else {
                                    "${localFolderEntries.size} supported items · no files copied"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (localFolderEntries.isEmpty()) {
                                Text(
                                    "No supported images or subfolders here.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            } else {
                                localFolderEntries.take(localFolderVisibleCount).forEach { entry ->
                                    TextButton(
                                        onClick = { openLocalFolderEntry(entry) },
                                        enabled = !isBusy,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            (if (entry.isDirectory) "Folder  ·  " else "Image  ·  ") + entry.displayName,
                                            modifier = Modifier.fillMaxWidth(),
                                            textAlign = TextAlign.Start,
                                            maxLines = 1
                                        )
                                    }
                                }
                                if (localFolderVisibleCount < localFolderEntries.size) {
                                    TextButton(
                                        onClick = {
                                            localFolderVisibleCount = (
                                                localFolderVisibleCount + 50
                                            ).coerceAtMost(localFolderEntries.size)
                                        },
                                        enabled = !isBusy,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text("Show more")
                                    }
                                }
                            }
                        }
                    }

                    val currentArchive = archiveIndex
                    if (currentArchive != null) {
                        Text(
                            archiveDisplayName ?: "Comic archive",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = { loadArchivePage(archivePageIndex - 1) },
                                enabled = !isBusy && archivePageIndex > 0,
                                modifier = Modifier.weight(1f)
                            ) { Text("Previous") }
                            Text(
                                "Page ${archivePageIndex + 1} of ${currentArchive.pages.size}",
                                modifier = Modifier.weight(1.1f),
                                textAlign = TextAlign.Center,
                                style = MaterialTheme.typography.labelMedium
                            )
                            OutlinedButton(
                                onClick = { loadArchivePage(archivePageIndex + 1) },
                                enabled = !isBusy && archivePageIndex < currentArchive.pages.lastIndex,
                                modifier = Modifier.weight(1f)
                            ) { Text("Next") }
                        }
                        OutlinedButton(
                            onClick = {
                                if (batchProgress != null) {
                                    activeJob?.cancel()
                                } else {
                                    translateAllArchivePages()
                                }
                            },
                            enabled = batchProgress != null || (!isBusy && currentArchive.pages.isNotEmpty()),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                if (batchProgress != null) {
                                    "Cancel batch"
                                } else {
                                    "Translate all ${currentArchive.pages.size} pages"
                                }
                            )
                        }
                        batchProgress?.let { progress ->
                            Text(
                                "Batch progress: ${progress.completedPages} / ${progress.totalPages} pages",
                                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    localFolderPageIndex?.let { pageIndex ->
                        val folderPages = LocalFolderReaderNavigationPolicy.imageEntries(localFolderEntries)
                        if (folderPages.isNotEmpty()) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        LocalFolderReaderNavigationPolicy
                                            .targetIndex(pageIndex, folderPages.size, -1)
                                            ?.let(::loadLocalFolderImage)
                                    },
                                    enabled = !isBusy &&
                                        LocalFolderReaderNavigationPolicy
                                            .targetIndex(pageIndex, folderPages.size, -1) != null,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("local-folder-previous")
                                ) { Text("Previous") }
                                Text(
                                    "Page ${pageIndex + 1} of ${folderPages.size}",
                                    modifier = Modifier.weight(1.2f),
                                    textAlign = TextAlign.Center,
                                    style = MaterialTheme.typography.labelMedium
                                )
                                OutlinedButton(
                                    onClick = {
                                        LocalFolderReaderNavigationPolicy
                                            .targetIndex(pageIndex, folderPages.size, 1)
                                            ?.let(::loadLocalFolderImage)
                                    },
                                    enabled = !isBusy &&
                                        LocalFolderReaderNavigationPolicy
                                            .targetIndex(pageIndex, folderPages.size, 1) != null,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("local-folder-next")
                                ) { Text("Next") }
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
                                    "Choose one image or a CBZ/ZIP archive from your device.",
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
                            val replacementBounds = remember(translations, currentImage) {
                                val originalBounds = translations.map { item ->
                                    OverlayReplacementBoundsPolicy.Bounds(
                                        item.bounds.left.toFloat(),
                                        item.bounds.top.toFloat(),
                                        item.bounds.right.toFloat(),
                                        item.bounds.bottom.toFloat()
                                    )
                                }
                                val expandedBounds = OverlayReplacementBoundsPolicy.expandAll(
                                    boxes = originalBounds,
                                    viewWidth = currentImage.width.toFloat(),
                                    viewHeight = currentImage.height.toFloat()
                                )
                                originalBounds.indices.map { index ->
                                    OverlayReplacementBoundsPolicy.constrainExpansion(
                                        original = originalBounds[index],
                                        expanded = expandedBounds[index],
                                        backgroundConfidence = translations[index].backgroundConfidence
                                    )
                                }
                            }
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
                                translations.forEachIndexed { itemIndex, item ->
                                    val translated = item.translatedText
                                    if (!translated.isNullOrBlank()) {
                                        val patch = replacementBounds.getOrNull(itemIndex)
                                        val overlay = ImagePreviewLayoutPolicy.mapBounds(
                                            left = patch?.left?.roundToInt() ?: item.bounds.left,
                                            top = patch?.top?.roundToInt() ?: item.bounds.top,
                                            right = patch?.right?.roundToInt() ?: item.bounds.right,
                                            bottom = patch?.bottom?.roundToInt() ?: item.bounds.bottom,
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
                                                    .background(
                                                        brush = if (item.backgroundHorizontal) {
                                                            Brush.horizontalGradient(
                                                                listOf(
                                                                    Color(item.backgroundStartColor),
                                                                    Color(item.backgroundEndColor)
                                                                )
                                                            )
                                                        } else {
                                                            Brush.verticalGradient(
                                                                listOf(
                                                                    Color(item.backgroundStartColor),
                                                                    Color(item.backgroundEndColor)
                                                                )
                                                            )
                                                        },
                                                        alpha = BackgroundPatchPolicy.opacity(item.backgroundConfidence)
                                                    )
                                                    .padding(horizontal = 2.dp, vertical = 1.dp),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                val writingMode = when (previewWritingMode) {
                                                    "vertical" -> TextWritingMode.VERTICAL
                                                    "horizontal" -> TextWritingMode.HORIZONTAL
                                                    else -> item.writingMode
                                                }
                                                val verticalCjk = writingMode == TextWritingMode.VERTICAL &&
                                                    OverlayTextTokenPolicy.containsCjk(translated)
                                                val verticalClusters = if (verticalCjk) {
                                                    OverlayTextTokenPolicy.splitGraphemeClusters(translated)
                                                        .filterNot { cluster -> cluster.all { it == '\n' || it == '\r' } }
                                                } else {
                                                    emptyList()
                                                }
                                                val verticalRuns = VerticalTextOrientationResolver.groupRuns(verticalClusters)
                                                val displayText = translated
                                                val fontSize = TextRegionLayoutPolicy.fontSizeSp(
                                                    text = translated,
                                                    widthDp = overlay.widthDp,
                                                    heightDp = overlay.heightDp,
                                                    fontScale = previewFontScale,
                                                    lineSpacing = previewLineSpacing,
                                                    vertical = verticalCjk
                                                )
                                                var fittedFontSize by remember(
                                                    item.bounds, displayText, fontSize,
                                                    previewFontScale, previewLineSpacing
                                                ) { mutableStateOf(fontSize) }
                                                val alignment = when (previewAlignment) {
                                                    "start" -> TextAlign.Start
                                                    "end" -> TextAlign.End
                                                    else -> TextAlign.Center
                                                }
                                                val horizontalLineBreakStyle = remember(displayText, verticalCjk) {
                                                    val languageTag = if (verticalCjk) {
                                                        null
                                                    } else {
                                                        OverlayTextTokenPolicy.lineBreakLanguageTag(displayText)
                                                    }
                                                    if (languageTag == null) {
                                                        TextStyle.Default
                                                    } else {
                                                        TextStyle.Default.copy(
                                                            localeList = LocaleList(languageTag),
                                                            lineBreak = LineBreak(
                                                                strategy = LineBreak.Strategy.HighQuality,
                                                                strictness = LineBreak.Strictness.Strict,
                                                                wordBreak = LineBreak.WordBreak.Phrase
                                                            )
                                                        )
                                                    }
                                                }
                                                if (verticalCjk) {
                                                    val density = LocalDensity.current
                                                    val fontSizeDp = with(density) { fittedFontSize.sp.toDp().value }
                                                    val lineHeightDp = fontSizeDp * previewLineSpacing
                                                    fun runExtent(run: VerticalTextRun): Float =
                                                        if (run.usesRotatedGlyphs) {
                                                            maxOf(
                                                                lineHeightDp,
                                                                run.text.codePointCount(0, run.text.length) * fontSizeDp * 0.58f
                                                            )
                                                        } else {
                                                            lineHeightDp
                                                        }
                                                    val columns = VerticalTextLayoutPolicy.packColumns(
                                                        verticalRuns,
                                                        overlay.heightDp,
                                                        ::runExtent
                                                    )
                                                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                                                        Row(
                                                            modifier = Modifier.fillMaxSize(),
                                                            horizontalArrangement = Arrangement.Center,
                                                            verticalAlignment = Alignment.CenterVertically
                                                        ) {
                                                            columns.asReversed().forEach { column ->
                                                                Column(
                                                                    modifier = Modifier.width((fontSizeDp * 1.2f).dp),
                                                                    horizontalAlignment = Alignment.CenterHorizontally,
                                                                    verticalArrangement = Arrangement.Center
                                                                ) {
                                                                    column.runs.forEach { run ->
                                                                        val rotated = run.usesRotatedGlyphs
                                                                        val runHeight = runExtent(run)
                                                                        if (rotated) {
                                                                            Box(
                                                                                modifier = Modifier
                                                                                    .width((fontSizeDp * 1.2f).dp)
                                                                                    .height(runHeight.dp),
                                                                                contentAlignment = Alignment.Center
                                                                            ) {
                                                                                Text(
                                                                                    run.renderText,
                                                                                    modifier = Modifier
                                                                                        .width(runHeight.dp)
                                                                                        .height((fontSizeDp * 1.2f).dp)
                                                                                        .graphicsLayer { rotationZ = 90f },
                                                                                    color = Color(OverlayColorPolicy.readableForegroundColor(item.backgroundColor)),
                                                                                    fontSize = fittedFontSize.sp,
                                                                                    lineHeight = (fittedFontSize * previewLineSpacing).sp,
                                                                                    textAlign = TextAlign.Center,
                                                                                    maxLines = 1,
                                                                                    softWrap = false,
                                                                                    overflow = TextOverflow.Clip
                                                                                )
                                                                            }
                                                                        } else {
                                                                            Text(
                                                                                run.renderText,
                                                                                modifier = Modifier.height(lineHeightDp.dp),
                                                                                color = Color(OverlayColorPolicy.readableForegroundColor(item.backgroundColor)),
                                                                                fontSize = fittedFontSize.sp,
                                                                                lineHeight = (fittedFontSize * previewLineSpacing).sp,
                                                                                textAlign = TextAlign.Center,
                                                                                maxLines = 1,
                                                                                overflow = TextOverflow.Clip,
                                                                                onTextLayout = { layout ->
                                                                                    if (layout.hasVisualOverflow && fittedFontSize > 4.5f) {
                                                                                        fittedFontSize = (fittedFontSize - 0.5f).coerceAtLeast(4.5f)
                                                                                    }
                                                                                }
                                                                            )
                                                                        }
                                                                    }
                                                                }
                                                            }
                                                        }
                                                    }
                                                } else {
                                                    Text(
                                                        displayText,
                                                        modifier = Modifier.fillMaxSize(),
                                                        color = Color(OverlayColorPolicy.readableForegroundColor(item.backgroundColor)),
                                                        style = horizontalLineBreakStyle,
                                                        fontSize = fittedFontSize.sp,
                                                        lineHeight = (fittedFontSize * previewLineSpacing).sp,
                                                        textAlign = alignment,
                                                        maxLines = Int.MAX_VALUE,
                                                        overflow = TextOverflow.Clip,
                                                        onTextLayout = { layout ->
                                                            val renderedLines = (0 until layout.lineCount).map { lineIndex ->
                                                                val start = layout.getLineStart(lineIndex)
                                                                val end = layout.getLineEnd(lineIndex, visibleEnd = true)
                                                                displayText.substring(start, end)
                                                            }
                                                            val violatesKinsoku = KinsokuLineBreakPolicy.hasLineBreakViolation(renderedLines)
                                                            if ((layout.hasVisualOverflow || violatesKinsoku) && fittedFontSize > 4.5f) {
                                                                fittedFontSize = (fittedFontSize - 0.5f).coerceAtLeast(4.5f)
                                                            }
                                                        }
                                                    )
                                                }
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

                        if (translations.any { !it.translatedText.isNullOrBlank() } && !cropMode) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(
                                        MaterialTheme.colorScheme.surfaceVariant,
                                        RoundedCornerShape(12.dp)
                                    )
                                    .padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text("Text appearance · this session", fontWeight = FontWeight.SemiBold)
                                Text("Font size · ${(previewFontScale * 100).toInt()}%", fontSize = 11.sp)
                                Slider(
                                    value = previewFontScale,
                                    onValueChange = { previewFontScale = it },
                                    valueRange = 0.65f..1.6f
                                )
                                Text("Line spacing · ${(previewLineSpacing * 100).toInt()}%", fontSize = 11.sp)
                                Slider(
                                    value = previewLineSpacing,
                                    onValueChange = { previewLineSpacing = it },
                                    valueRange = 0.8f..1.4f
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    listOf("start", "center", "end").forEach { alignment ->
                                        TextButton(
                                            onClick = { previewAlignment = alignment },
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Text(
                                                alignment.replaceFirstChar { it.uppercase() },
                                                color = if (previewAlignment == alignment) {
                                                    MaterialTheme.colorScheme.primary
                                                } else MaterialTheme.colorScheme.onSurface
                                            )
                                        }
                                    }
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    listOf("auto", "horizontal", "vertical").forEach { mode ->
                                        TextButton(
                                            onClick = { previewWritingMode = mode },
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Text(
                                                mode.replaceFirstChar { it.uppercase() },
                                                color = if (previewWritingMode == mode) {
                                                    MaterialTheme.colorScheme.primary
                                                } else MaterialTheme.colorScheme.onSurface
                                            )
                                        }
                                    }
                                }
                                Text(
                                    "Background patches are opaque only on uniform bubble fills; textured artwork is left visible.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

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
                                                archiveTranslationsByPage = archiveTranslationsByPage - archivePageIndex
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
                                        item.sourceLanguage?.let { "Detected language · ${languageDisplayName(it) ?: it}" }
                                            ?: "Language not confidently identified",
                                        fontSize = 11.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    OutlinedTextField(
                                        value = item.sourceText,
                                        onValueChange = { editedText ->
                                            val updatedTranslations = translations.mapIndexed { itemIndex, current ->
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
                                            translations = updatedTranslations
                                            if (archiveIndex != null) {
                                                archiveTranslationsByPage = archiveTranslationsByPage +
                                                    (archivePageIndex to updatedTranslations)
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

                OutlinedButton(
                    onClick = { folderPicker.launch(null) },
                    enabled = !isBusy,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Browse Local Folder")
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
                    OutlinedButton(
                        onClick = {
                            archivePicker.launch(
                                arrayOf(
                                    "application/zip",
                                    "application/x-zip-compressed",
                                    "application/vnd.comicbook+zip",
                                    "application/x-cbz",
                                    "application/octet-stream"
                                )
                            )
                        },
                        enabled = !isBusy,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("CBZ/ZIP")
                    }
                    Button(
                        onClick = {
                            val currentImage = image ?: return@Button
                            activeJob?.cancel()
                            activeJob = scope.launch {
                                isBusy = true
                                statusMessage = "Reading text and translating with installed offline models…"
                                try {
                                    val (results, message) = recognizeAndTranslatePage(currentImage)
                                    translations = results
                                    if (archiveIndex != null) {
                                        archiveTranslationsByPage = archiveTranslationsByPage +
                                            (archivePageIndex to results)
                                    }
                                    statusMessage = message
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
                    onClick = { if (canDismiss) onDismiss() },
                    enabled = canDismiss,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Close & Discard Session")
                }
            }
        }
    }
}
