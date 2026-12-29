package com.claude.webtoontranslator

import android.content.Intent
import android.content.pm.PackageManager
import android.media.projection.MediaProjectionManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.claude.webtoontranslator.ocr.OnlineTranslationManager
import com.claude.webtoontranslator.ocr.OfflineLanguageModelManager
import com.claude.webtoontranslator.ocr.TranslationManager
import com.claude.webtoontranslator.service.OverlayService
import com.claude.webtoontranslator.util.SettingsDataStore
import kotlinx.coroutines.launch

@Composable
fun SettingsDialog(settingsDataStore: SettingsDataStore, onDismiss: () -> Unit) {
    val scope = rememberCoroutineScope()
    val context = androidx.compose.ui.platform.LocalContext.current
    val themeMode by settingsDataStore.themeMode.collectAsState(initial = "system")
    val mode by settingsDataStore.translationMode.collectAsState(initial = "offline")
    val targetLang by settingsDataStore.onlineTargetLanguage.collectAsState(initial = "en")
    val onlineProvider by settingsDataStore.onlineProvider.collectAsState(initial = "mymemory")
    val geminiApiKey by settingsDataStore.geminiApiKey.collectAsState(initial = "")
    val performanceMode by settingsDataStore.performanceMode.collectAsState(initial = "balanced")
    val hasSavedArea by settingsDataStore.hasSavedArea.collectAsState(initial = false)
    val geminiModel by settingsDataStore.geminiModel.collectAsState(initial = "gemini-3.8-flash")
    var modelInput by remember(geminiModel) { mutableStateOf(geminiModel) }
    val sourceLanguage by settingsDataStore.sourceLanguage.collectAsState(initial = "auto")
    var sourceMenu by remember { mutableStateOf(false) }
    val sourceOptions = listOf("auto" to "Automatic", "ko" to "Korean", "ja" to "Japanese",
        "zh" to "Chinese", "es" to "Spanish", "fr" to "French", "en" to "English")
    val savedGlossary by settingsDataStore.glossary.collectAsState(initial = "")
    var glossaryInput by remember(savedGlossary) { mutableStateOf(savedGlossary) }
    val fontScale by settingsDataStore.fontScale.collectAsState(initial = 1f)
    val fontFamily by settingsDataStore.fontFamily.collectAsState(initial = "default")
    val fontStyle by settingsDataStore.fontStyle.collectAsState(initial = "normal")
    val backgroundStyle by settingsDataStore.backgroundStyle.collectAsState(initial = "lens")
    val opacity by settingsDataStore.opacity.collectAsState(initial = 0.92f)
    var scaleDraft by remember(fontScale) { mutableFloatStateOf(fontScale) }
    var opacityDraft by remember(opacity) { mutableFloatStateOf(opacity) }
    val offlineModelManager = remember { OfflineLanguageModelManager() }
    var downloadingModels by remember { mutableStateOf(false) }
    var installedOfflineLanguages by remember { mutableStateOf<Set<String>>(emptySet()) }
    var geminiKeyInput by remember(geminiApiKey) { mutableStateOf(geminiApiKey) }
    var showGeminiKey by remember { mutableStateOf(false) }
    var showTargetLanguageMenu by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { installedOfflineLanguages = offlineModelManager.installedLanguages() }

                AlertDialog(
                    onDismissRequest = { onDismiss() },
                    title = {
                        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text("Settings", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                            Text("Personalize your translation experience", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    },
                    text = {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text("Performance", fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                            listOf("fast" to "Fast", "balanced" to "Balanced", "quality" to "Quality").forEach { (value, label) ->
                                ScanModeOption(
                                    title = label,
                                    description = when (value) {
                                        "fast" -> "Lowest processing time and battery use."
                                        "quality" -> "Maximum OCR coverage."
                                        else -> "Recommended balance."
                                    },
                                    selected = performanceMode == value,
                                    onClick = { scope.launch { settingsDataStore.setPerformanceMode(value) } }
                                )
                            }
                            Text("Appearance", fontWeight = FontWeight.SemiBold, fontSize = 17.sp)
                            Text("Choose how the app looks.", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf("system" to "System", "light" to "Light", "dark" to "Dark").forEach { (value, label) ->
                                    FilterChip(
                                        selected = themeMode == value,
                                        onClick = { scope.launch { settingsDataStore.setThemeMode(value) } },
                                        label = { Text(label) },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                            Text("Source language", fontWeight = FontWeight.SemiBold)
                            Text("Choose a language when automatic detection is uncertain.",
                                fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Box {
                                OutlinedButton(onClick = { sourceMenu = true }) {
                                    Text(sourceOptions.firstOrNull { it.first == sourceLanguage }?.second ?: "Automatic")
                                }
                                DropdownMenu(expanded = sourceMenu, onDismissRequest = { sourceMenu = false }) {
                                    sourceOptions.forEach { (code, label) ->
                                        DropdownMenuItem(text = { Text(label) }, onClick = {
                                            sourceMenu = false
                                            scope.launch { settingsDataStore.setSourceLanguage(code) }
                                        })
                                    }
                                }
                            }
                            Text("Overlay appearance", fontWeight = FontWeight.SemiBold)
                            Text("Text size", fontSize = 12.sp)
                            Slider(value = scaleDraft, onValueChange = { scaleDraft = it },
                                onValueChangeFinished = { scope.launch { settingsDataStore.setFontScale(scaleDraft) } },
                                valueRange = 0.5f..2.5f)
                            Text("Background opacity", fontSize = 12.sp)
                            Slider(value = opacityDraft, onValueChange = { opacityDraft = it },
                                onValueChangeFinished = { scope.launch { settingsDataStore.setOpacity(opacityDraft) } },
                                valueRange = 0f..1f)
                            Text("Font", fontSize = 12.sp)
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                listOf("default" to "Default", "serif" to "Serif", "monospace" to "Mono").forEach { (value, label) ->
                                    FilterChip(selected = fontFamily == value, onClick = {
                                        scope.launch { settingsDataStore.setFontFamily(value) }
                                    }, label = { Text(label) })
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                listOf("normal" to "Normal", "bold" to "Bold", "italic" to "Italic").forEach { (value, label) ->
                                    FilterChip(selected = fontStyle == value, onClick = {
                                        scope.launch { settingsDataStore.setFontStyle(value) }
                                    }, label = { Text(label) })
                                }
                            }
                            Text("Background", fontSize = 12.sp)
                            listOf("lens" to "Sampled", "white" to "White", "dark" to "Dark",
                                "bubble" to "Bubble", "transparent" to "Clear").chunked(3).forEach { row ->
                                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    row.forEach { (value, label) ->
                                        FilterChip(selected = backgroundStyle == value, onClick = {
                                            scope.launch { settingsDataStore.setBackgroundStyle(value) }
                                        }, label = { Text(label) })
                                    }
                                }
                            }
                            Divider()
                            Text("Gemini", fontWeight = FontWeight.SemiBold, fontSize = 17.sp)
                            Text(
                                "Your Gemini API key is encrypted with Android Keystore and is never committed to GitHub.",
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            OutlinedTextField(
                                value = geminiKeyInput,
                                onValueChange = { geminiKeyInput = it },
                                modifier = Modifier.fillMaxWidth(),
                                singleLine = true,
                                label = { Text("Gemini API key") },
                                placeholder = { Text("Paste your Gemini API key") },
                                visualTransformation =
                                    if (showGeminiKey) VisualTransformation.None
                                    else PasswordVisualTransformation(),
                                trailingIcon = {
                                    TextButton(onClick = { showGeminiKey = !showGeminiKey }) {
                                        Text(if (showGeminiKey) "Hide" else "Show")
                                    }
                                }
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = {
                                        scope.launch {
                                            settingsDataStore.setGeminiApiKey(geminiKeyInput.trim())
                                            Toast.makeText(context, "Gemini key saved.", Toast.LENGTH_SHORT).show()
                                        }
                                    },
                                    modifier = Modifier.weight(1f)
                                ) { Text("Save key") }
                                OutlinedButton(
                                    onClick = {
                                        geminiKeyInput = ""
                                        scope.launch {
                                            settingsDataStore.setGeminiApiKey("")
                                            Toast.makeText(context, "Gemini key cleared.", Toast.LENGTH_SHORT).show()
                                        }
                                    },
                                    modifier = Modifier.weight(1f)
                                ) { Text("Clear") }
                            }
                            Divider()
                            if (mode == "online") {
                                Text("Online engine", fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    FilterChip(selected = onlineProvider == "mymemory", onClick = { scope.launch { settingsDataStore.setOnlineProvider("mymemory") } }, label = { Text("Free fallback") })
                                    FilterChip(selected = onlineProvider == "gemini", onClick = { scope.launch { settingsDataStore.setOnlineProvider("gemini") } }, label = { Text("Gemini") })
                                }
                            }
                            Divider()
                            Text("Online target language", fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                            Box {
                                val currentLabel = OnlineTranslationManager.SUPPORTED_TARGET_LANGUAGES.firstOrNull { it.first == targetLang }?.second ?: "English"
                                OutlinedButton(onClick = { showTargetLanguageMenu = true }, modifier = Modifier.fillMaxWidth()) { Text(currentLabel) }
                                DropdownMenu(expanded = showTargetLanguageMenu, onDismissRequest = { showTargetLanguageMenu = false }) {
                                    OnlineTranslationManager.SUPPORTED_TARGET_LANGUAGES.forEach { (code, label) ->
                                        DropdownMenuItem(text = { Text(label) }, onClick = {
                                            showTargetLanguageMenu = false
                                            scope.launch { settingsDataStore.setOnlineTargetLanguage(code) }
                                        })
                                    }
                                }
                            }
                            OutlinedTextField(
                                value = modelInput, onValueChange = { modelInput = it.trim() },
                                label = { Text("Gemini model ID") }, singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedButton(
                                onClick = { scope.launch { settingsDataStore.setGeminiModel(modelInput) } },
                                enabled = modelInput.matches(Regex("[A-Za-z0-9._-]+"))
                            ) { Text("Save model") }
                            Text("Translation glossary", fontWeight = FontWeight.SemiBold)
                            Text("For Gemini, enter one source = translation pair per line.",
                                fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            OutlinedTextField(value = glossaryInput, onValueChange = { glossaryInput = it.take(4000) },
                                modifier = Modifier.fillMaxWidth(), minLines = 3, label = { Text("Glossary") })
                            OutlinedButton(onClick = { scope.launch { settingsDataStore.setGlossary(glossaryInput) } }) {
                                Text("Save glossary")
                            }
                            Divider()
                            Text("Offline language models", fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                            Text(
                                "Install only the languages you need. Installed models work without internet.",
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            offlineModelManager.languages.forEach { language ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(language.label, fontWeight = FontWeight.Medium)
                                        Text(
                                            if (language.code in installedOfflineLanguages) "Downloaded on this device" else "Not installed",
                                            fontSize = 11.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    if (language.code in installedOfflineLanguages) {
                                        OutlinedButton(
                                            onClick = {
                                                if (!downloadingModels) {
                                                    downloadingModels = true
                                                    scope.launch {
                                                        try {
                                                            offlineModelManager.remove(language.code)
                                                            installedOfflineLanguages = offlineModelManager.installedLanguages()
                                                            Toast.makeText(context, "${language.label} model removed.", Toast.LENGTH_SHORT).show()
                                                        } catch (_: Exception) {
                                                            Toast.makeText(context, "Couldn't remove the model.", Toast.LENGTH_LONG).show()
                                                        } finally {
                                                            downloadingModels = false
                                                        }
                                                    }
                                                }
                                            },
                                            enabled = !downloadingModels
                                        ) { Text("Remove") }
                                    } else {
                                        Button(
                                            onClick = {
                                                if (!downloadingModels) {
                                                    downloadingModels = true
                                                    scope.launch {
                                                        try {
                                                            offlineModelManager.install(language.code)
                                                            installedOfflineLanguages = offlineModelManager.installedLanguages()
                                                            Toast.makeText(context, "${language.label} model installed.", Toast.LENGTH_SHORT).show()
                                                        } catch (_: Exception) {
                                                            Toast.makeText(context, "Download failed. Check your internet connection.", Toast.LENGTH_LONG).show()
                                                        } finally {
                                                            downloadingModels = false
                                                        }
                                                    }
                                                }
                                            },
                                            enabled = !downloadingModels
                                        ) { Text("Install") }
                                    }
                                }
                                Divider()
                            }
                            Text("${installedOfflineLanguages.size} of ${offlineModelManager.languages.size} language models installed", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text("Scan area", fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                            Text(if (hasSavedArea) "A saved scan area is available." else "No saved area yet.", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(
                                    onClick = {
                                        scope.launch { settingsDataStore.setScanMode("select_area") }
                                        onDismiss()
                                        Toast.makeText(context, "Start Overlay, then use the floating button to select the area.", Toast.LENGTH_SHORT).show()
                                    },
                                    modifier = Modifier.weight(1f)
                                ) { Text("Select Area") }
                                OutlinedButton(
                                    onClick = {
                                        scope.launch {
                                            settingsDataStore.clearSavedScanArea()
                                            settingsDataStore.setScanMode("whole_screen")
                                        }
                                        Toast.makeText(context, "Saved area cleared.", Toast.LENGTH_SHORT).show()
                                    },
                                    modifier = Modifier.weight(1f),
                                    enabled = hasSavedArea
                                ) { Text("Clear Area") }
                            }
                            Divider()
                            Text("Current mode: " + if (mode == "online") "Online" else "Offline", fontSize = 13.sp)
                            Text("Online provider: " + if (onlineProvider == "gemini") "Gemini AI" else "Free fallback", fontSize = 13.sp)
                            Text("Performance: " + performanceMode.replaceFirstChar { it.uppercase() }, fontSize = 13.sp)
                        }
                    },
                    confirmButton = {
                        TextButton(onClick = { onDismiss() }) { Text("Done") }
                    },
                    shape = RoundedCornerShape(28.dp),
                    containerColor = MaterialTheme.colorScheme.surface,
                    titleContentColor = MaterialTheme.colorScheme.onSurface,
                    textContentColor = MaterialTheme.colorScheme.onSurface
                )
}
