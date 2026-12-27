package com.claude.webtoontranslator.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.claude.webtoontranslator.MainActivity
import org.junit.Assert.assertTrue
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

        assertTrue(
            composeRule.onAllNodesWithText("Stories Beyond Language.").fetchSemanticsNodes().isEmpty()
        )
        assertTrue(
            composeRule.onAllNodesWithText("PRIVATE BY DEFAULT").fetchSemanticsNodes().isEmpty()
        )
        assertTrue(
            composeRule.onAllNodesWithText("The floating button and translations only appear over other apps after you grant the required permissions.")
                .fetchSemanticsNodes().isEmpty()
        )
    }

    @Test
    fun imageStudioKeepsItsCloseActionVisibleOnEdgeToEdgeDisplays() {
        composeRule.onNodeWithText("Translate an Image").performClick()

        composeRule.onNodeWithText("Image Translation Studio").assertIsDisplayed()
        // The close action is outside the scrollable work area; if it is hidden
        // behind system bars or the resized window, this assertion fails.
        composeRule.onNodeWithText("Close & Discard Session").assertIsDisplayed()
    }

    @Test
    fun studioToolbarCloseButtonDiscardsSessionAndReturnsHome() {
        composeRule.onNodeWithText("Translate an Image").performClick()
        composeRule.onNodeWithText("Image Translation Studio").assertIsDisplayed()

        composeRule.onNodeWithTag("studio-toolbar-close").assertIsDisplayed()
        composeRule.onNodeWithTag("studio-toolbar-close").performClick()

        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithText("Image Translation Studio")
                .fetchSemanticsNodes().isEmpty()
        }
        composeRule.onNodeWithText("Translate an Image").assertIsDisplayed()
    }

    @Test
    fun notificationsAreOptionalAndCanBeManagedFromSettings() {
        composeRule.onNodeWithContentDescription("Open settings and about IRISORA").performClick()

        composeRule.onNodeWithText("Permissions").assertIsDisplayed()
        composeRule.onNodeWithTag("notification-settings-button")
            .performScrollTo()
            .assertIsDisplayed()
        composeRule.onNodeWithText("Manage notification settings").assertIsDisplayed()
    }

    @Test
    fun settingsAllowManualSourceLanguageForAmbiguousPages() {
        composeRule.onNodeWithContentDescription("Open settings and about IRISORA").performClick()
        composeRule.onNodeWithText("Source language").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Auto-detect").performScrollTo().performClick()
        composeRule.onNodeWithText("Japanese (ja)").performClick()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithText("Japanese (ja)").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText("Japanese (ja)").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun privacyAndAboutExplanationsAreAvailableInSettings() {
        composeRule.onNodeWithContentDescription("Open settings and about IRISORA").performClick()

        composeRule.onNodeWithText("About IRISORA").assertIsDisplayed()
        composeRule.onNodeWithText("Privacy & data").assertIsDisplayed()
        composeRule.onNodeWithText("Permissions").assertIsDisplayed()
    }
}
