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
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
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
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.claude.webtoontranslator.studio.ImageTranslationStudioDialog
import com.claude.webtoontranslator.ocr.OfflineLanguageCatalog
import com.claude.webtoontranslator.ocr.OnlineTranslationManager
import com.claude.webtoontranslator.ocr.OfflineLanguageModelManager
import com.claude.webtoontranslator.ocr.preserveCancellationOrDefault
import com.claude.webtoontranslator.service.OverlayService
import com.claude.webtoontranslator.util.SettingsDataStore
import com.google.mlkit.nl.translate.TranslateLanguage
import java.util.Locale
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    private var pendingStartAfterOverlayPermission = false
    private var pendingAllowOnlineTranslationForSession = false

    private val notificationPermissionLauncher =
        registerForActivityResult(
            ActivityResultContracts.RequestPermission()
        ) { _ ->
            requestMediaProjection()
        }

    private val mediaProjectionLauncher =
        registerForActivityResult(
            ActivityResultContracts.StartActivityForResult()
        ) { result ->

            if (
                result.resultCode == RESULT_OK &&
                result.data != null
            ) {

                val intent =
                    Intent(
                        this,
                        OverlayService::class.java
                    ).apply {

                        putExtra(
                            OverlayService.EXTRA_RESULT_CODE,
                            result.resultCode
                        )

                        putExtra(
                            OverlayService.EXTRA_RESULT_DATA,
                            result.data
                        )

                        putExtra(
                            OverlayService.EXTRA_ALLOW_ONLINE_TRANSLATION,
                            pendingAllowOnlineTranslationForSession
                        )
                    }

                try {

                    ContextCompat.startForegroundService(
                        this,
                        intent
                    )
                    pendingAllowOnlineTranslationForSession = false

                    Toast.makeText(
                        this,
                        "Overlay starting…",
                        Toast.LENGTH_SHORT
                    ).show()

                } catch (e: Exception) {
                    pendingAllowOnlineTranslationForSession = false

                    Toast.makeText(
                        this,
                        "Couldn't start the overlay service: ${e.message}",
                        Toast.LENGTH_LONG
                    ).show()
                }

            } else {
                pendingAllowOnlineTranslationForSession = false

                Toast.makeText(
                    this,
                    "Screen capture permission wasn't granted, so the overlay can't start.",
                    Toast.LENGTH_LONG
                ).show()
            }
        }

    override fun onCreate(
        savedInstanceState: Bundle?
    ) {

        super.onCreate(
            savedInstanceState
        )

        setContent {
            val settingsDataStore = remember { SettingsDataStore(this) }
            val themeMode by settingsDataStore.themeMode.collectAsState(initial = "system")
            val systemDark = androidx.compose.foundation.isSystemInDarkTheme()
            val useDarkTheme = when (themeMode) {
                "dark" -> true
                "light" -> false
                else -> systemDark
            }
            val scheme = if (useDarkTheme) {
                darkColorScheme(
                    primary = Color(0xFFF5F5F5),
                    onPrimary = Color(0xFF080808),
                    secondary = Color(0xFFB8B8B8),
                    background = Color(0xFF080808),
                    surface = Color(0xFF111111),
                    surfaceVariant = Color(0xFF202020),
                    onSurface = Color(0xFFF2F2F2),
                    onSurfaceVariant = Color(0xFFBDBDBD),
                    outline = Color(0xFF777777)
                )
            } else {
                lightColorScheme(
                    primary = Color(0xFF111111),
                    onPrimary = Color.White,
                    secondary = Color(0xFF555555),
                    background = Color(0xFFFFFFFF),
                    surface = Color(0xFFFFFFFF),
                    surfaceVariant = Color(0xFFF0F0F0),
                    onSurface = Color(0xFF1B1822),
                    onSurfaceVariant = Color(0xFF555555),
                    outline = Color(0xFF888888)
                )
            }
            MaterialTheme(colorScheme = scheme) {
                MainScreen(
                    onStartOverlay = { allowOnline -> startOverlayFlow(allowOnline) },
                    settingsDataStore = settingsDataStore
                )
            }
        }
    }

    override fun onResume() {

        super.onResume()

        if (
            pendingStartAfterOverlayPermission
        ) {

            checkOverlayPermissionWithRetry(
                attemptsLeft = 5
            )
        }
    }

    private fun checkOverlayPermissionWithRetry(
        attemptsLeft: Int
    ) {

        if (
            Settings.canDrawOverlays(this)
        ) {

            pendingStartAfterOverlayPermission =
                false

            requestNotificationPermissionThenProject()

            return
        }

        if (
            attemptsLeft <= 0
        ) {

            pendingStartAfterOverlayPermission =
                false
            pendingAllowOnlineTranslationForSession = false

            Toast.makeText(
                this,
                "\"Display over other apps\" isn't granted yet. Please enable it and tap Start Overlay again.",
                Toast.LENGTH_LONG
            ).show()

            return
        }

        android.os.Handler(
            android.os.Looper.getMainLooper()
        ).postDelayed({

            checkOverlayPermissionWithRetry(
                attemptsLeft - 1
            )

        }, 400)
    }

    private fun startOverlayFlow(allowOnlineTranslation: Boolean) {
        pendingAllowOnlineTranslationForSession = allowOnlineTranslation

        Toast.makeText(
            this,
            "Checking permissions…",
            Toast.LENGTH_SHORT
        ).show()

        if (
            !Settings.canDrawOverlays(this)
        ) {

            pendingStartAfterOverlayPermission =
                true

            try {

                val intent =
                    Intent(
                        Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                        Uri.parse(
                            "package:$packageName"
                        )
                    )

                startActivity(intent)

            } catch (e: Exception) {

                pendingStartAfterOverlayPermission =
                    false
                pendingAllowOnlineTranslationForSession = false

                Toast.makeText(
                    this,
                    "Couldn't open overlay permission settings on this device: ${e.message}",
                    Toast.LENGTH_LONG
                ).show()
            }

            return
        }

        requestNotificationPermissionThenProject()
    }

    private fun requestNotificationPermissionThenProject() {

        if (
            Build.VERSION.SDK_INT >=
            Build.VERSION_CODES.TIRAMISU
        ) {

            val granted =
                ContextCompat.checkSelfPermission(
                    this,
                    android.Manifest.permission.POST_NOTIFICATIONS
                ) ==
                    PackageManager.PERMISSION_GRANTED

            if (!granted) {

                notificationPermissionLauncher.launch(
                    android.Manifest.permission.POST_NOTIFICATIONS
                )

                return
            }
        }

        requestMediaProjection()
    }

    private fun requestMediaProjection() {

        try {

            val manager =
                getSystemService(
                    MEDIA_PROJECTION_SERVICE
                ) as MediaProjectionManager

            mediaProjectionLauncher.launch(
                manager.createScreenCaptureIntent()
            )

        } catch (e: Exception) {
            pendingAllowOnlineTranslationForSession = false

            Toast.makeText(
                this,
                "Couldn't start screen capture permission dialog: ${e.message}",
                Toast.LENGTH_LONG
            ).show()
        }
    }
}

@Composable
fun MainScreen(
    onStartOverlay: (Boolean) -> Unit,
    settingsDataStore: SettingsDataStore
) {

    val scope =
        rememberCoroutineScope()

    LaunchedEffect(Unit) {
        // Upgrade API keys saved by older versions from plaintext to Keystore-backed ciphertext.
        settingsDataStore.migrateGeminiApiKeyIfNeeded()
    }

    val context = androidx.compose.ui.platform.LocalContext.current
    val themeMode by settingsDataStore.themeMode.collectAsState(initial = "system")

    val mode by
        settingsDataStore
            .translationMode
            .collectAsState(
                initial = "offline"
            )

    val targetLang by
        settingsDataStore
            .onlineTargetLanguage
            .collectAsState(
                initial = "en"
            )

    val onlineProvider by
        settingsDataStore
            .onlineProvider
            .collectAsState(initial = "mymemory")

    val geminiApiKey by
        settingsDataStore
            .geminiApiKey
            .collectAsState(initial = "")

    val performanceMode by
        settingsDataStore
            .performanceMode
            .collectAsState(initial = "fast")

    val sourceLanguage by settingsDataStore.sourceLanguage.collectAsState(initial = "auto")
    val sourceLanguageChoices = remember(mode, targetLang) {
        OfflineLanguageCatalog.sourceLanguageCodes(
            availableLanguageCodes = TranslateLanguage.getAllLanguages(),
            targetLanguageCode = if (mode == "online") targetLang else TranslateLanguage.ENGLISH
        )
    }

    var downloadingModels by remember { mutableStateOf(false) }
    val offlineModelManager = remember { OfflineLanguageModelManager() }
    var installedOfflineLanguages by remember { mutableStateOf<Set<String>>(emptySet()) }
    var showSettings by remember { mutableStateOf(false) }
    var showImageStudio by remember { mutableStateOf(false) }
    var showOnlineConsent by remember { mutableStateOf(false) }
    var geminiKeyInput by remember(geminiApiKey) { mutableStateOf(geminiApiKey) }
    var showGeminiKey by remember { mutableStateOf(false) }
    var showTargetLanguageMenu by remember { mutableStateOf(false) }
    var showSourceLanguageMenu by remember { mutableStateOf(false) }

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

    LaunchedEffect(showSettings) {
        if (showSettings) {
            installedOfflineLanguages = offlineModelManager.installedLanguages()
        }
    }

    LaunchedEffect(sourceLanguage, sourceLanguageChoices) {
        if (sourceLanguage != "auto" && sourceLanguage !in sourceLanguageChoices) {
            settingsDataStore.setSourceLanguage("auto")
        }
    }

    Surface(
        modifier =
            Modifier.fillMaxSize()
    ) {

        Column(

            modifier =
                Modifier
                    .fillMaxSize()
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
                    .background(
                        Color(0xFF080808),
                        RoundedCornerShape(20.dp)
                    ),
                contentAlignment = Alignment.Center
            ) {
                Image(
                    painter = painterResource(id = R.drawable.ic_launcher_foreground),
                    contentDescription = "IRISORA logo",
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(2.dp)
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
                Text(
                    "IRISORA",
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.weight(1f)
                )
                IconButton(
                    onClick = { showSettings = true },
                    modifier = Modifier.semantics(mergeDescendants = true) {
                        contentDescription = "Open settings"
                    }
                ) {
                    Text("⚙", fontSize = 24.sp)
                }
            }

            Text(
                "Stories Beyond Language.",
                modifier = Modifier.fillMaxWidth(),
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(Modifier.height(14.dp))

            Surface(
                shape = RoundedCornerShape(50.dp),
                color = MaterialTheme.colorScheme.secondary
            ) {
                Text(
                    if (mode == "online") "ONLINE" else "OFFLINE",
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSecondary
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

                    "Auto-detects supported text languages and overlays a translation into your chosen language."

                } else {

                    "Reads supported Latin-script languages plus Korean, Japanese, and Chinese text on screen and overlays an English translation over the original."
                },

                fontSize = 15.sp,

                color =
                    MaterialTheme.colorScheme.onSurfaceVariant,

                modifier =
                    Modifier.padding(
                        horizontal = 8.dp
                    )
            )

            Spacer(Modifier.height(16.dp))
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceVariant
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "PRIVATE BY DEFAULT",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.8.sp,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            "NO HISTORY",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Text(
                        "Offline mode processes on-device. IRISORA does not save comic screenshots, OCR text, or translations, and does not keep a history.",
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        "Online mode sends OCR text—not screenshots—only after you approve each session. Provider data handling follows its terms.",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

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
                    Text(
                        if (performanceMode == "fast") "Fast" else "Full coverage",
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("fast" to "Fast", "full" to "Full coverage").forEach { (value, label) ->
                        FilterChip(
                            selected = performanceMode == value,
                            onClick = { scope.launch { settingsDataStore.setPerformanceMode(value) } },
                            label = { Text(label) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                Text(
                    if (performanceMode == "fast") {
                        "Prioritizes the last detected Japanese or Korean script and falls back when needed. Chinese keeps full coverage."
                    } else {
                        "Runs all four script recognizers for broader coverage on mixed or difficult pages."
                    },
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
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
                    onClick = {
                        if (mode == "online") {
                            showOnlineConsent = true
                        } else {
                            onStartOverlay(false)
                        }
                    },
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

            Spacer(Modifier.height(10.dp))

            OutlinedButton(
                onClick = { showImageStudio = true },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp),
                shape = RoundedCornerShape(16.dp)
            ) {
                Text(
                    "Translate an Image",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold
                )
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
                            if (mode == "online") {
                                "Recognized OCR text is sent to the selected provider only after you approve each overlay session."
                            } else {
                                "Uses downloaded on-device translation models. Comic text stays on this device."
                            },
                            fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        modifier = Modifier.semantics {
                            contentDescription = "Use online translation"
                        },
                        checked = mode == "online",
                        onCheckedChange = { isOnline ->
                            scope.launch {
                                settingsDataStore.setTranslationMode(if (isOnline) "online" else "offline")
                            }
                            if (isOnline) {
                                Toast.makeText(
                                    context,
                                    "Online mode requires approval when you start each overlay session.",
                                    Toast.LENGTH_LONG
                                ).show()
                            }
                        },
                        colors = SwitchDefaults.colors()
                    )
                }

            }

            Spacer(Modifier.height(20.dp))
            if (showSettings) {
                AlertDialog(
                    onDismissRequest = { showSettings = false },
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
                            Column(
                                modifier = Modifier.selectableGroup(),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                listOf("fast" to "Fast", "full" to "Full coverage").forEach { (value, label) ->
                                    ScanModeOption(
                                        title = label,
                                        description = if (value == "fast") {
                                            "Prioritizes the last detected Japanese or Korean script and falls back when needed. Chinese keeps full coverage."
                                        } else {
                                            "Runs all four script recognizers for broader coverage on mixed or difficult pages."
                                        },
                                        selected = performanceMode == value,
                                        onClick = { scope.launch { settingsDataStore.setPerformanceMode(value) } }
                                    )
                                }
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
                            HorizontalDivider()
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
                            HorizontalDivider()
                            if (mode == "online") {
                                Text("Online engine", fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    FilterChip(selected = onlineProvider == "mymemory", onClick = { scope.launch { settingsDataStore.setOnlineProvider("mymemory") } }, label = { Text("MyMemory · no key") })
                                    FilterChip(selected = onlineProvider == "gemini", onClick = { scope.launch { settingsDataStore.setOnlineProvider("gemini") } }, label = { Text("Gemini") })
                                }
                            }
                            HorizontalDivider()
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
                            HorizontalDivider()
                            Text("Source language", fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                            Text(
                                "Set a known comic language to override automatic detection in the floating scanner. Image Studio also has a session-only override.",
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Box {
                                val sourceLabel = if (sourceLanguage == "auto") {
                                    "Automatic detection"
                                } else {
                                    Locale.forLanguageTag(sourceLanguage).getDisplayLanguage(Locale.getDefault())
                                        .takeIf { it.isNotBlank() } ?: sourceLanguage.uppercase(Locale.ROOT)
                                }
                                OutlinedButton(
                                    onClick = { showSourceLanguageMenu = true },
                                    modifier = Modifier.fillMaxWidth()
                                ) { Text(sourceLabel) }
                                DropdownMenu(
                                    expanded = showSourceLanguageMenu,
                                    onDismissRequest = { showSourceLanguageMenu = false }
                                ) {
                                    DropdownMenuItem(
                                        text = { Text("Automatic detection") },
                                        onClick = {
                                            showSourceLanguageMenu = false
                                            scope.launch { settingsDataStore.setSourceLanguage("auto") }
                                        }
                                    )
                                    sourceLanguageChoices.forEach { code ->
                                        val label = Locale.forLanguageTag(code).getDisplayLanguage(Locale.getDefault())
                                            .takeIf { it.isNotBlank() } ?: code.uppercase(Locale.ROOT)
                                        DropdownMenuItem(
                                            text = { Text(label) },
                                            onClick = {
                                                showSourceLanguageMenu = false
                                                scope.launch { settingsDataStore.setSourceLanguage(code) }
                                            }
                                        )
                                    }
                                }
                            }
                            Text("Offline language models", fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                            Text(
                                "Install only the languages you need. Downloads require Wi-Fi to avoid unexpected mobile-data use. Installed models work without internet.",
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
                                                            val removed = preserveCancellationOrDefault(defaultValue = false) {
                                                                offlineModelManager.remove(language.code)
                                                                installedOfflineLanguages = offlineModelManager.installedLanguages()
                                                                true
                                                            }
                                                            if (removed) {
                                                                Toast.makeText(context, "${language.label} model removed.", Toast.LENGTH_SHORT).show()
                                                            } else {
                                                                Toast.makeText(context, "Couldn't remove the model.", Toast.LENGTH_LONG).show()
                                                            }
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
                                                            val installed = preserveCancellationOrDefault(defaultValue = false) {
                                                                offlineModelManager.install(language.code)
                                                                installedOfflineLanguages = offlineModelManager.installedLanguages()
                                                                true
                                                            }
                                                            if (installed) {
                                                                Toast.makeText(context, "${language.label} model installed.", Toast.LENGTH_SHORT).show()
                                                            } else {
                                                                Toast.makeText(context, "Download failed. Check your internet connection.", Toast.LENGTH_LONG).show()
                                                            }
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
                                HorizontalDivider()
                            }
                            Text("${installedOfflineLanguages.size} of ${offlineModelManager.languages.size} language models installed", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text("Scan area", fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                            Text(if (hasSavedArea) "A saved scan area is available." else "No saved area yet.", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(
                                    onClick = {
                                        scope.launch { settingsDataStore.setScanMode("select_area") }
                                        showSettings = false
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
                            HorizontalDivider()
                            Text("Current mode: " + if (mode == "online") "Online" else "Offline", fontSize = 13.sp)
                            Text("Online provider: " + if (onlineProvider == "gemini") "Gemini AI (API key)" else "MyMemory (no API key)", fontSize = 13.sp)
                            Text(
                                "Performance: " + if (performanceMode == "fast") "Fast" else "Full coverage",
                                fontSize = 13.sp
                            )
                        }
                    },
                    confirmButton = {
                        TextButton(onClick = { showSettings = false }) { Text("Done") }
                    },
                    shape = RoundedCornerShape(28.dp),
                    containerColor = MaterialTheme.colorScheme.surface,
                    titleContentColor = MaterialTheme.colorScheme.onSurface,
                    textContentColor = MaterialTheme.colorScheme.onSurface
                )
            }

            if (showImageStudio) {
                ImageTranslationStudioDialog(
                    onDismiss = { showImageStudio = false }
                )
            }

            if (showOnlineConsent) {
                val providerName = if (onlineProvider == "gemini") "Google Gemini" else "MyMemory"
                val fallbackDisclosure = if (onlineProvider == "gemini") " MyMemory may also receive text if Gemini returns an unusable result." else ""
                AlertDialog(
                    onDismissRequest = { showOnlineConsent = false },
                    title = { Text("Allow online translation for this session?") },
                    text = {
                        Text(
                            "IRISORA will send recognized OCR text to $providerName when you scan.$fallbackDisclosure The captured screenshot itself is not sent through this text-translation path. The provider may process or retain submitted text under its own terms. IRISORA keeps results only in the active session and discards them when the session ends."
                        )
                    },
                    confirmButton = {
                        TextButton(
                            onClick = {
                                showOnlineConsent = false
                                onStartOverlay(true)
                            }
                        ) { Text("Allow for this session") }
                    },
                    dismissButton = {
                        TextButton(onClick = { showOnlineConsent = false }) { Text("Cancel") }
                    },
                    shape = RoundedCornerShape(24.dp),
                    containerColor = MaterialTheme.colorScheme.surface,
                    titleContentColor = MaterialTheme.colorScheme.onSurface,
                    textContentColor = MaterialTheme.colorScheme.onSurface
                )
            }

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
            .selectable(
                selected = selected,
                enabled = enabled,
                role = androidx.compose.ui.semantics.Role.RadioButton,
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

                onClick = null,

                enabled = enabled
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
                            MaterialTheme.colorScheme.onSurface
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
