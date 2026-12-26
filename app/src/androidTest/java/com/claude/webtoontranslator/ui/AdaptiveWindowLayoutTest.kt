package com.claude.webtoontranslator.ui

import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.UiDevice
import com.claude.webtoontranslator.MainActivity
import kotlin.math.abs
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AdaptiveWindowLayoutTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun homeAndStudioKeepReadableMaximumWidthsOnLargeLandscapeWindow() {
        val device = UiDevice.getInstance(InstrumentationRegistry.getInstrumentation())
        val originalSizeOverride = Regex("Override size: (\\d+x\\d+)")
            .find(device.executeShellCommand("wm size"))?.groupValues?.get(1)
        val originalDensityOverride = Regex("Override density: (\\d+)")
            .find(device.executeShellCommand("wm density"))?.groupValues?.get(1)

        try {
            // Simulate a 1,200dp-wide tablet window on the Android 16 emulator.
            device.executeShellCommand("wm size 2400x1600")
            device.executeShellCommand("wm density 320")
            device.waitForIdle()

            composeRule.waitUntil(timeoutMillis = 10_000) {
                composeRule.activity.window.decorView.width >= 2_000
            }
            composeRule.waitForIdle()

            val density = composeRule.activity.resources.displayMetrics.density
            val rootWidthDp = composeRule.activity.window.decorView.width / density
            val homeButton = composeRule.onNodeWithText("Start Overlay")
                .fetchSemanticsNode().boundsInRoot
            val homeWidthDp = homeButton.width / density
            val homeCenterDp = homeButton.center.x / density

            assertTrue("The test window should be wider than a phone", rootWidthDp >= 1_100f)
            assertTrue("Home controls should stay within the 560dp content cap", homeWidthDp <= 561f)
            assertTrue(
                "The capped home column should be horizontally centered",
                abs(homeCenterDp - rootWidthDp / 2f) <= 3f
            )

            composeRule.onNodeWithText("Translate an Image").performClick()
            val studioCloseButton = composeRule.onNodeWithText("Close & Discard Session")
                .fetchSemanticsNode().boundsInRoot
            val studioCloseWidthDp = studioCloseButton.width / density
            assertTrue(
                "The studio should remain usable without stretching beyond 960dp",
                studioCloseWidthDp in 560f..961f
            )
        } finally {
            if (originalSizeOverride != null) {
                device.executeShellCommand("wm size $originalSizeOverride")
            } else {
                device.executeShellCommand("wm size reset")
            }
            if (originalDensityOverride != null) {
                device.executeShellCommand("wm density $originalDensityOverride")
            } else {
                device.executeShellCommand("wm density reset")
            }
        }
    }
}
