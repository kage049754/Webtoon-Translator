package com.claude.webtoontranslator.service

/** User-facing explanation for an OCR scan that produced no translated overlays. */
internal object OverlayScanStatusPolicy {
    data class Message(
        val label: String,
        val explanation: String,
        val accessibilityDescription: String
    )

    fun forScan(detectedTextCount: Int, mode: String): Message {
        require(detectedTextCount >= 0) { "Detected text count cannot be negative" }

        return when {
            detectedTextCount == 0 -> Message(
                label = "NO TEXT",
                explanation = "No readable text was detected. Try a sharper image, a larger scan area, or Full OCR mode.",
                accessibilityDescription = "No readable text detected. Try a sharper image, a larger scan area, or Full OCR mode. Tap to scan again."
            )
            mode.equals("online", ignoreCase = true) -> Message(
                label = "NO RESULT",
                explanation = "Text was detected, but the online provider returned no usable translation. Check the connection and target language.",
                accessibilityDescription = "Text detected, but online translation was unavailable. Check the connection and target language. Tap to scan again."
            )
            else -> Message(
                label = "NO TRANS",
                explanation = "Text was detected, but no offline translation was produced. Check the detected source language and install its model in Settings.",
                accessibilityDescription = "Text detected, but no offline translation was produced. Check the detected source language and install its model in Settings. Tap to scan again."
            )
        }
    }
}
