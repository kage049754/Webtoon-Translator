package com.claude.webtoontranslator.service

/** User-facing explanation for an OCR scan that produced no translated overlays. */
internal object OverlayScanStatusPolicy {
    data class Message(
        val label: String,
        val explanation: String
    )

    fun forScan(detectedTextCount: Int, mode: String): Message {
        require(detectedTextCount >= 0) { "Detected text count cannot be negative" }

        return when {
            detectedTextCount == 0 -> Message(
                label = "NO TEXT",
                explanation = "No readable text was detected. Try a sharper image, a larger scan area, or Full OCR mode."
            )
            mode.equals("online", ignoreCase = true) -> Message(
                label = "NO RESULT",
                explanation = "Text was detected, but the online provider returned no usable translation. Check the connection and target language."
            )
            else -> Message(
                label = "NO TRANS",
                explanation = "Text was detected, but no offline translation was produced. Check the detected source language and install its model in Settings."
            )
        }
    }
}
