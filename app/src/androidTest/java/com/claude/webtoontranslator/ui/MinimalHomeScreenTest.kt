package com.claude.webtoontranslator.ui

import androidx.compose.ui.test.assertDoesNotExist
import androidx.compose.ui.test.assertExists
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.claude.webtoontranslator.MainActivity
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MinimalHomeScreenTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun homeShowsOnlyPrimaryControlsAndModeSelectors() {
        composeRule.onNodeWithText("IRISORA").assertIsDisplayed()
        composeRule.onNodeWithText("Offline").assertIsDisplayed()
        composeRule.onNodeWithText("Performance").assertIsDisplayed()
        composeRule.onNodeWithText("Fast").assertIsDisplayed()
        composeRule.onNodeWithText("Full").assertIsDisplayed()
        composeRule.onNodeWithText("Start Overlay").assertIsDisplayed()
        composeRule.onNodeWithText("Scan Area").assertIsDisplayed()
        composeRule.onNodeWithText("Translate an Image").assertIsDisplayed()

        composeRule.onNodeWithText("Stories Beyond Language.").assertDoesNotExist()
        composeRule.onNodeWithText("PRIVATE BY DEFAULT").assertDoesNotExist()
        composeRule.onNodeWithText(
            "The floating button and translations only appear over other apps after you grant the required permissions."
        ).assertDoesNotExist()
    }

    @Test
    fun privacyAndAboutExplanationsAreAvailableInSettings() {
        composeRule.onNodeWithContentDescription("Open settings and about IRISORA").performClick()

        composeRule.onNodeWithText("About IRISORA").assertIsDisplayed()
        composeRule.onNodeWithText("Privacy & data").assertExists()
        composeRule.onNodeWithText("Permissions").assertExists()
        composeRule.onNodeWithText("No history. Comic screenshots, recognized OCR text, and translations stay in the active session and are discarded when it ends. Downloaded offline language models remain on this device.")
            .assertExists()
    }
}
