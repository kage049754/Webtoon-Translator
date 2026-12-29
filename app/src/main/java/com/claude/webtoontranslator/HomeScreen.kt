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
import androidx.compose.foundation.Image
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
import androidx.compose.ui.res.painterResource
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
fun MainScreen(
    onStartOverlay: () -> Unit,
    settingsDataStore: SettingsDataStore
) {

    val scope =
        rememberCoroutineScope()

    LaunchedEffect(Unit) {
        // Upgrade API keys saved by older versions from plaintext to Keystore-backed ciphertext.
        settingsDataStore.migrateGeminiApiKeyIfNeeded()
    }

    val context = androidx.compose.ui.platform.LocalContext.current

    val mode by
        settingsDataStore
            .translationMode
            .collectAsState(
                initial = "offline"
            )

    val performanceMode by
        settingsDataStore
            .performanceMode
            .collectAsState(initial = "balanced")

    val liveScanning by settingsDataStore.liveScanning.collectAsState(initial = false)
    var showSettings by remember { mutableStateOf(false) }

    val scanMode by
        settingsDataStore
            .scanMode
            .collectAsState(
                initial = "whole_screen"
            )

    val hasSavedArea by
        settingsDataStore
            .hasSavedArea
            .collectAsState(
                initial = false
            )

    Surface(
        modifier =
            Modifier.fillMaxSize()
    ) {

        Column(

            modifier =
                Modifier
                    .fillMaxSize()
                    .safeDrawingPadding()
                    .padding(24.dp)
                    .verticalScroll(
                        rememberScrollState()
                    ),

            horizontalAlignment =
                Alignment.CenterHorizontally,

            verticalArrangement =
                Arrangement.Top
        ) {

            // =================================================
            // APP ICON
            // =================================================

            Box(
                modifier = Modifier
                    .size(72.dp)
                    .background(Color(0xFF101010), RoundedCornerShape(20.dp)),
                contentAlignment = Alignment.Center
            ) {
                Image(
                    painter = painterResource(id = R.drawable.ic_launcher_foreground),
                    contentDescription = "IRISORA logo",
                    modifier = Modifier.fillMaxSize().padding(12.dp)
                )
            }

            Spacer(
                modifier =
                    Modifier.height(24.dp)
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        "IRISORA",
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        "Stories Beyond Language",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = { showSettings = true }) {
                    Text("⚙", fontSize = 24.sp)
                }
            }

            Spacer(Modifier.height(6.dp))

            Surface(
                shape = RoundedCornerShape(50.dp),
                color = MaterialTheme.colorScheme.secondaryContainer
            ) {
                Text(
                    if (mode == "online") "ONLINE" else "OFFLINE",
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Color.White
                )
            }

            Spacer(
                modifier =
                    Modifier.height(12.dp)
            )

            Text(

                if (
                    mode == "online"
                ) {

                    "Detects supported text on screen and translates it into your chosen language."

                } else {

                    "Reads Korean, Japanese, Chinese, Spanish, or French text on screen and overlays an English translation right on top of the original."
                },

                fontSize = 15.sp,

                color =
                    Color(0xFFB0AAB8),

                modifier =
                    Modifier.padding(
                        horizontal = 8.dp
                    )
            )

            Spacer(Modifier.height(18.dp))
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(16.dp))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Performance", fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
                    Text(performanceMode.replaceFirstChar { it.uppercase() }, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("fast" to "Fast", "balanced" to "Balanced", "quality" to "Quality").forEach { (value, label) ->
                        FilterChip(
                            selected = performanceMode == value,
                            onClick = { scope.launch { settingsDataStore.setPerformanceMode(value) } },
                            label = { Text(label) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                Text(
                    when (performanceMode) {
                        "fast" -> "Uses the last detected script and periodically checks all scripts."
                        "quality" -> "Enlarges smaller images for recognition when possible."
                        else -> "Checks all supported scripts at the original image size."
                    },
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(Modifier.weight(1f)) {
                    Text("Live scanning", fontWeight = FontWeight.SemiBold)
                    Text("Refresh translations as the screen changes.", fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Switch(checked = liveScanning, onCheckedChange = {
                    scope.launch { settingsDataStore.setLiveScanning(it) }
                })
            }

            Spacer(Modifier.height(20.dp))

            // =================================================
            // START BUTTON
            // =================================================

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = onStartOverlay,
                    modifier = Modifier
                        .weight(1.35f)
                        .height(56.dp),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors()
                ) {
                    Text(
                        "Start Overlay",
                        fontSize = 17.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                OutlinedButton(
                    onClick = {
                        scope.launch {
                            if (!hasSavedArea) {
                                settingsDataStore.setScanMode("select_area")
                                Toast.makeText(
                                    context,
                                    "Start Overlay, then drag to select and save your scan area.",
                                    Toast.LENGTH_SHORT
                                ).show()
                            } else if (scanMode == "last_selected_area") {
                                settingsDataStore.setScanMode("whole_screen")
                                Toast.makeText(
                                    context,
                                    "Full screen mode selected.",
                                    Toast.LENGTH_SHORT
                                ).show()
                            } else {
                                settingsDataStore.setScanMode("last_selected_area")
                                Toast.makeText(
                                    context,
                                    "Last selected scan area selected.",
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                        }
                    },
                    modifier = Modifier
                        .weight(0.85f)
                        .height(56.dp),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Text(
                        when {
                            !hasSavedArea -> "Scan Area"
                            scanMode == "last_selected_area" -> "Full Screen"
                            else -> "Saved Area"
                        },
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            Spacer(
                modifier =
                    Modifier.height(12.dp)
            )

            Text(

                "The floating button and translations only appear over other apps after you grant the required permissions.",

                fontSize = 12.sp,

                color =
                    MaterialTheme.colorScheme.onSurfaceVariant,

                modifier =
                    Modifier.padding(
                        horizontal = 8.dp
                    )
            )

            Spacer(
                modifier =
                    Modifier.height(28.dp)
            )

            // =================================================
            // SIMPLE MODE / PROVIDER
            // =================================================

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(16.dp))
                    .padding(16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(if (mode == "online") "Online mode" else "Offline mode", fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                        Text(
                            if (mode == "online") "Uses Gemini or the free fallback." else "Uses downloaded on-device translation models.",
                            fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = mode == "online",
                        onCheckedChange = { isOnline ->
                            scope.launch { settingsDataStore.setTranslationMode(if (isOnline) "online" else "offline") }
                        },
                        colors = SwitchDefaults.colors()
                    )
                }

            }

            Spacer(Modifier.height(20.dp))
            if (showSettings) {
                SettingsDialog(settingsDataStore = settingsDataStore, onDismiss = { showSettings = false })
            }

            InstructionRow(step = "1", text = "Tap Start Overlay and grant the permissions.")
            InstructionRow(step = "2", text = "Open your webtoon or manga app.")
            InstructionRow(step = "3", text = "Tap the floating search button to scan.")
            InstructionRow(step = "4", text = "Tap the stop button to clear the translation.")
            InstructionRow(step = "5", text = "Hold the floating button for 3 seconds to close the overlay.")

            Spacer(
                modifier =
                    Modifier.height(40.dp)
            )

        }
    }
}

@Composable
fun ScanModeOption(
    title: String,
    description: String,
    selected: Boolean,
    enabled: Boolean = true,
    onClick: () -> Unit
) {

    Surface(
    modifier =
        Modifier
            .fillMaxWidth()
            .clickable(
                enabled = enabled,
                onClick = onClick
            ),

    shape =
        RoundedCornerShape(12.dp),

    color =
        if (selected)
            MaterialTheme.colorScheme.secondaryContainer
        else
            MaterialTheme.colorScheme.surface
) {

        Row(

            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(14.dp),

            verticalAlignment =
                Alignment.CenterVertically
        ) {

            RadioButton(

                selected =
                    selected,

                onClick =
                    if (enabled)
                        onClick
                    else
                        null,

                enabled =
                    enabled
            )

            Spacer(
                modifier =
                    Modifier.width(10.dp)
            )

            Column {

                Text(

                    title,

                    fontSize = 15.sp,

                    fontWeight =
                        FontWeight.SemiBold,

                    color =
                        if (enabled)
                            Color.White
                        else
                            MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
                )

                Text(

                    description,

                    fontSize = 11.sp,

                    color =
                        if (enabled)
                            MaterialTheme.colorScheme.onSurfaceVariant
                        else
                            MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
                )
            }
        }
    }
}

@Composable
fun InstructionRow(
    step: String,
    text: String
) {

    Row(

        modifier =
            Modifier
                .fillMaxWidth()
                .padding(vertical = 6.dp),

        verticalAlignment =
            Alignment.CenterVertically
    ) {

        Box(

            modifier =
                Modifier
                    .size(26.dp)
                    .background(
                        MaterialTheme.colorScheme.secondaryContainer,
                        RoundedCornerShape(8.dp)
                    ),

            contentAlignment =
                Alignment.Center
        ) {

            Text(
                step,
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
                fontWeight = FontWeight.Bold
            )
        }

        Spacer(
            modifier =
                Modifier.width(12.dp)
        )

        Text(
            text,
            fontSize = 14.sp,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}
