package com.claude.webtoontranslator.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color

/**
 * IRISORA's surfaces, controls, dialogs, and semantic states use a neutral palette.
 * Keep all Material 3 tokens explicit so unassigned defaults cannot introduce
 * violet/blue container tints into an otherwise monochrome interface.
 */
internal fun irisoraColorScheme(useDarkTheme: Boolean): ColorScheme =
    if (useDarkTheme) {
        darkColorScheme(
            primary = Color(0xFFF5F5F5),
            onPrimary = Color(0xFF080808),
            primaryContainer = Color(0xFF333333),
            onPrimaryContainer = Color(0xFFF5F5F5),
            inversePrimary = Color(0xFF4A4A4A),
            secondary = Color(0xFFB8B8B8),
            onSecondary = Color(0xFF111111),
            secondaryContainer = Color(0xFF2D2D2D),
            onSecondaryContainer = Color(0xFFF0F0F0),
            tertiary = Color(0xFF9A9A9A),
            onTertiary = Color(0xFF111111),
            tertiaryContainer = Color(0xFF383838),
            onTertiaryContainer = Color(0xFFF0F0F0),
            background = Color(0xFF080808),
            onBackground = Color(0xFFF5F5F5),
            surface = Color(0xFF111111),
            onSurface = Color(0xFFF2F2F2),
            surfaceVariant = Color(0xFF202020),
            onSurfaceVariant = Color(0xFFBDBDBD),
            surfaceTint = Color(0xFFF5F5F5),
            inverseSurface = Color(0xFFE8E8E8),
            inverseOnSurface = Color(0xFF171717),
            error = Color(0xFFD0D0D0),
            onError = Color(0xFF111111),
            errorContainer = Color(0xFF3A3A3A),
            onErrorContainer = Color(0xFFF2F2F2),
            outline = Color(0xFF777777),
            outlineVariant = Color(0xFF4A4A4A),
            scrim = Color(0x99000000),
            surfaceBright = Color(0xFF363636),
            surfaceDim = Color(0xFF0A0A0A),
            surfaceContainer = Color(0xFF191919),
            surfaceContainerHigh = Color(0xFF222222),
            surfaceContainerHighest = Color(0xFF2C2C2C),
            surfaceContainerLow = Color(0xFF121212),
            surfaceContainerLowest = Color(0xFF080808)
        )
    } else {
        lightColorScheme(
            primary = Color(0xFF111111),
            onPrimary = Color(0xFFFFFFFF),
            primaryContainer = Color(0xFFE5E5E5),
            onPrimaryContainer = Color(0xFF171717),
            inversePrimary = Color(0xFFBDBDBD),
            secondary = Color(0xFF555555),
            onSecondary = Color(0xFFFFFFFF),
            secondaryContainer = Color(0xFFEDEDED),
            onSecondaryContainer = Color(0xFF252525),
            tertiary = Color(0xFF777777),
            onTertiary = Color(0xFFFFFFFF),
            tertiaryContainer = Color(0xFFE4E4E4),
            onTertiaryContainer = Color(0xFF222222),
            background = Color(0xFFFFFFFF),
            onBackground = Color(0xFF1A1A1A),
            surface = Color(0xFFFFFFFF),
            onSurface = Color(0xFF1A1A1A),
            surfaceVariant = Color(0xFFF0F0F0),
            onSurfaceVariant = Color(0xFF555555),
            surfaceTint = Color(0xFF111111),
            inverseSurface = Color(0xFF292929),
            inverseOnSurface = Color(0xFFF2F2F2),
            error = Color(0xFF555555),
            onError = Color(0xFFFFFFFF),
            errorContainer = Color(0xFFE8E8E8),
            onErrorContainer = Color(0xFF202020),
            outline = Color(0xFF888888),
            outlineVariant = Color(0xFFC8C8C8),
            scrim = Color(0x99000000),
            surfaceBright = Color(0xFFFFFFFF),
            surfaceDim = Color(0xFFDCDCDC),
            surfaceContainer = Color(0xFFF3F3F3),
            surfaceContainerHigh = Color(0xFFECECEC),
            surfaceContainerHighest = Color(0xFFE4E4E4),
            surfaceContainerLow = Color(0xFFFAFAFA),
            surfaceContainerLowest = Color(0xFFFFFFFF)
        )
    }
