package com.claude.webtoontranslator.service

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class OverlayScanStatusPolicyTest {
    @Test fun distinguishesNoDetectedTextFromMissingOnlineTranslation() {
        val message = OverlayScanStatusPolicy.forScan(detectedTextCount = 0, mode = "online")

        assertEquals("NO TEXT", message.label)
        assertEquals(
            "No readable text was detected. Try a sharper image, a larger scan area, or Full OCR mode.",
            message.explanation
        )
        assertEquals(
            "No readable text detected. Try a sharper image, a larger scan area, or Full OCR mode. Tap to scan again.",
            message.accessibilityDescription
        )
    }

    @Test fun explainsOnlineProviderFailureWhenTextWasDetected() {
        val message = OverlayScanStatusPolicy.forScan(detectedTextCount = 3, mode = "online")

        assertEquals("NO RESULT", message.label)
        assertEquals(
            "Text was detected, but the online provider returned no usable translation. Check the connection and target language.",
            message.explanation
        )
        assertEquals(
            "Text detected, but online translation was unavailable. Check the connection and target language. Tap to scan again.",
            message.accessibilityDescription
        )
    }

    @Test fun explainsMissingOfflineTranslationModelWhenTextWasDetected() {
        val message = OverlayScanStatusPolicy.forScan(detectedTextCount = 1, mode = "offline")

        assertEquals("NO TRANS", message.label)
        assertEquals(
            "Text was detected, but no offline translation was produced. Check the detected source language and install its model in Settings.",
            message.explanation
        )
        assertEquals(
            "Text detected, but no offline translation was produced. Check the detected source language and install its model in Settings. Tap to scan again.",
            message.accessibilityDescription
        )
    }

    @Test fun treatsModeCaseInsensitivelyAndRejectsNegativeCounts() {
        assertEquals(
            "NO RESULT",
            OverlayScanStatusPolicy.forScan(detectedTextCount = 1, mode = "ONLINE").label
        )
        assertThrows(IllegalArgumentException::class.java) {
            OverlayScanStatusPolicy.forScan(detectedTextCount = -1, mode = "offline")
        }
    }
}
