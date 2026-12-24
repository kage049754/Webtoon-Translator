package com.claude.webtoontranslator.service

import android.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BackgroundPatchPolicyTest {
    @Test fun uniformBubbleRingAllowsAnOpaqueReplacementPatch() {
        val samples = List(12) { Color.rgb(250, 248, 244) }
        val confidence = BackgroundPatchPolicy.confidence(samples, Color.rgb(250, 248, 244))
        assertEquals(1f, confidence, 0.001f)
        assertEquals(0.96f, BackgroundPatchPolicy.opacity(confidence), 0.001f)
    }

    @Test fun texturedArtworkUsesTransparentFallback() {
        val samples = listOf(
            Color.BLACK, Color.WHITE, Color.RED, Color.BLUE,
            Color.GREEN, Color.YELLOW, Color.CYAN, Color.MAGENTA
        )
        val confidence = BackgroundPatchPolicy.confidence(samples, Color.rgb(128, 128, 128))
        assertTrue(confidence < 0.55f)
        assertEquals(0f, BackgroundPatchPolicy.opacity(confidence), 0.001f)
    }

    @Test fun uncertainGradientUsesReducedPatchOpacity() {
        val samples = listOf(
            Color.rgb(225, 225, 225), Color.rgb(235, 235, 235),
            Color.rgb(245, 245, 245), Color.rgb(255, 255, 255)
        )
        val confidence = BackgroundPatchPolicy.confidence(samples, Color.rgb(240, 240, 240))
        assertTrue(confidence in 0.55f..0.78f)
        assertEquals(0.42f, BackgroundPatchPolicy.opacity(confidence), 0.001f)
    }
}
