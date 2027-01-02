package com.claude.webtoontranslator.ui.theme

import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Test

class IrisoraColorSchemeTest {
    @Test
    fun darkSchemeKeepsAllMaterial3V121ColorRolesNeutral() {
        assertNeutralPalette(irisoraColorScheme(useDarkTheme = true))
    }

    @Test
    fun lightSchemeKeepsAllMaterial3V121ColorRolesNeutral() {
        assertNeutralPalette(irisoraColorScheme(useDarkTheme = false))
    }

    private fun assertNeutralPalette(scheme: androidx.compose.material3.ColorScheme) {
        val colors = listOf(
            scheme.primary,
            scheme.onPrimary,
            scheme.primaryContainer,
            scheme.onPrimaryContainer,
            scheme.inversePrimary,
            scheme.secondary,
            scheme.onSecondary,
            scheme.secondaryContainer,
            scheme.onSecondaryContainer,
            scheme.tertiary,
            scheme.onTertiary,
            scheme.tertiaryContainer,
            scheme.onTertiaryContainer,
            scheme.background,
            scheme.onBackground,
            scheme.surface,
            scheme.onSurface,
            scheme.surfaceVariant,
            scheme.onSurfaceVariant,
            scheme.surfaceTint,
            scheme.inverseSurface,
            scheme.inverseOnSurface,
            scheme.error,
            scheme.onError,
            scheme.errorContainer,
            scheme.onErrorContainer,
            scheme.outline,
            scheme.outlineVariant,
            scheme.scrim,
            scheme.surfaceBright,
            scheme.surfaceDim,
            scheme.surfaceContainer,
            scheme.surfaceContainerHigh,
            scheme.surfaceContainerHighest,
            scheme.surfaceContainerLow,
            scheme.surfaceContainerLowest
        )

        assertEquals("Compose Material 3 1.2.1 exposes 36 color roles", 36, colors.size)
        colors.forEachIndexed { index, color -> assertNeutral(index, color) }
    }

    private fun assertNeutral(index: Int, color: Color) {
        assertEquals("Token $index must have neutral red/green channels", color.red, color.green, 0.001f)
        assertEquals("Token $index must have neutral green/blue channels", color.green, color.blue, 0.001f)
    }
}
