package com.claude.webtoontranslator.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.UiDevice
import com.claude.webtoontranslator.MainActivity
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PredictiveBackNavigationTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun systemBackGestureDismissesStudioAndReturnsToHome() {
        val device = UiDevice.getInstance(InstrumentationRegistry.getInstrumentation())
        val previousNavigationMode = device.executeShellCommand(
            "settings get secure navigation_mode"
        ).trim()

        try {
            // Use gesture navigation so this exercises OnBackInvoked rather than
            // relying on the legacy KEYCODE_BACK path disabled for target API 36.
            device.executeShellCommand("settings put secure navigation_mode 2")
            device.waitForIdle()

            composeRule.onNodeWithText("Translate an Image").performClick()
            composeRule.onNodeWithText("Image Translation Studio").assertIsDisplayed()

            assertTrue(
                "The system edge gesture should be accepted",
                device.swipe(
                    1,
                    device.displayHeight / 2,
                    device.displayWidth / 3,
                    device.displayHeight / 2,
                    30
                )
            )

            composeRule.waitUntil(timeoutMillis = 5_000) {
                composeRule.onAllNodesWithText("Image Translation Studio")
                    .fetchSemanticsNodes().isEmpty()
            }
            composeRule.onNodeWithText("Translate an Image").assertIsDisplayed()
        } finally {
            previousNavigationMode.toIntOrNull()?.let { mode ->
                device.executeShellCommand(
                    "settings put secure navigation_mode $mode"
                )
            }
        }
    }
}
