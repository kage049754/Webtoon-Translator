package com.claude.webtoontranslator.studio

import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.fetchSemanticsNode
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class StudioStatusAccessibilityTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun statusMessageIsExposedAsPoliteLiveRegion() {
        val message = "Image ready. Nothing has been saved."

        composeRule.setContent {
            MaterialTheme {
                StudioStatusMessage(message)
            }
        }

        val semantics = composeRule.onNodeWithText(message).fetchSemanticsNode().config
        assertEquals(
            LiveRegionMode.Polite,
            semantics[SemanticsProperties.LiveRegion]
        )
    }
}
