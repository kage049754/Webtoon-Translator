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
import androidx.activity.enableEdgeToEdge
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

class MainActivity : ComponentActivity() {

    private var pendingStartAfterOverlayPermission = false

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
                    }

                try {

                    ContextCompat.startForegroundService(
                        this,
                        intent
                    )

                    Toast.makeText(
                        this,
                        "Overlay starting…",
                        Toast.LENGTH_SHORT
                    ).show()

                } catch (e: Exception) {

                    Toast.makeText(
                        this,
                        "Couldn't start the overlay service: ${e.message}",
                        Toast.LENGTH_LONG
                    ).show()
                }

            } else {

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

        enableEdgeToEdge()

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
                    primary = Color(0xFFB9A7FF),
                    onPrimary = Color(0xFF24134F),
                    secondary = Color(0xFF8BD8CD),
                    background = Color(0xFF111318),
                    surface = Color(0xFF191B22),
                    surfaceVariant = Color(0xFF292C35),
                    onSurface = Color(0xFFE6E1EA),
                    onSurfaceVariant = Color(0xFFC2BDCA),
                    outline = Color(0xFF77717F)
                )
            } else {
                lightColorScheme(
                    primary = Color(0xFF5B43A8),
                    onPrimary = Color.White,
                    secondary = Color(0xFF176B62),
                    background = Color(0xFFF7F5FC),
                    surface = Color(0xFFFFFFFF),
                    surfaceVariant = Color(0xFFECE8F5),
                    onSurface = Color(0xFF1B1822),
                    onSurfaceVariant = Color(0xFF625D6B),
                    outline = Color(0xFF817B89)
                )
            }
            MaterialTheme(colorScheme = scheme) {
                MainScreen(
                    onStartOverlay = { startOverlayFlow() },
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

    private fun startOverlayFlow() {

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

            Toast.makeText(
                this,
                "Couldn't start screen capture permission dialog: ${e.message}",
                Toast.LENGTH_LONG
            ).show()
        }
    }
}

