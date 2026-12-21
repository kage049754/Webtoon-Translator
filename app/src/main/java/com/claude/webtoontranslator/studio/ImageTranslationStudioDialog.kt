package com.claude.webtoontranslator.studio

import android.graphics.Bitmap
import android.graphics.Rect
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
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
import androidx.compose.material3.Divider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.claude.webtoontranslator.ocr.TextRecognitionManager
import com.claude.webtoontranslator.ocr.TranslationManager
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private data class StudioTranslation(
    val sourceText: String,
    val translatedText: String?,
    val bounds: Rect
)

/**
 * Single-image, in-memory translation session. Closing this dialog releases
 * the preview bitmap and ML Kit clients. It deliberately has no save/history
 * or upload path; this first studio version uses installed offline models only.
 */
@Composable
fun ImageTranslationStudioDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val recognizer = remember { TextRecognitionManager() }
    val translator = remember { TranslationManager() }

    var image by remember { mutableStateOf<Bitmap?>(null) }
    var translations by remember { mutableStateOf<List<StudioTranslation>>(emptyList()) }
    var isBusy by remember { mutableStateOf(false) }
    var statusMessage by remember { mutableStateOf("Choose a comic page to begin.") }
    var activeJob by remember { mutableStateOf<Job?>(null) }

    DisposableEffect(Unit) {
        onDispose {
            activeJob?.cancel()
            runCatching { recognizer.close() }
            runCatching { translator.close() }
        }
    }

    DisposableEffect(image) {
        val ownedBitmap = image
        onDispose {
            if (ownedBitmap != null && !ownedBitmap.isRecycled) {
                ownedBitmap.recycle()
            }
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
                    val decoded = ImageSessionImporter.decode(context, uri)
                    image = decoded
                    translations = emptyList()
                    statusMessage = "Image ready. Nothing has been saved."
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    statusMessage = "The image could not be opened. Choose another image."
                } finally {
                    isBusy = false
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
                            "One page · temporary session",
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

                Divider()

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
                            }
                        }
                        Text(
                            "Preview: ${currentImage.width} × ${currentImage.height} pixels · translated text is overlaid in memory",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 11.sp
                        )

                        if (translations.isNotEmpty()) {
                            Divider()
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
                                    Text(item.sourceText, fontSize = 13.sp)
                                    Text(
                                        item.translatedText ?: "No installed offline model could translate this text.",
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (item.translatedText == null) {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        } else {
                                            MaterialTheme.colorScheme.primary
                                        }
                                    )
                                }
                            }
                        }
                    }

                    Text(
                        statusMessage,
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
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
                                    val blocks = withContext(Dispatchers.Default) {
                                        recognizer.recognize(currentImage, performanceMode = "full")
                                    }
                                    if (blocks.isEmpty()) {
                                        translations = emptyList()
                                        statusMessage = "No readable text was detected in this image."
                                    } else {
                                        val results = withContext(Dispatchers.Default) {
                                            blocks.map { block ->
                                                val translated = translator.detectAndTranslate(block.text)
                                                StudioTranslation(
                                                    sourceText = block.text,
                                                    translatedText = translated?.translatedText,
                                                    bounds = Rect(block.boundingBox)
                                                )
                                            }
                                        }
                                        translations = results
                                        statusMessage = if (results.any { it.translatedText != null }) {
                                            "Translated using installed on-device models. No content was uploaded."
                                        } else {
                                            "Text was detected, but no installed offline model could translate it. Install a source-language model in Settings."
                                        }
                                    }
                                } catch (cancelled: CancellationException) {
                                    throw cancelled
                                } catch (_: Exception) {
                                    statusMessage = "The image could not be processed. Try another image."
                                } finally {
                                    isBusy = false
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
