package com.claude.webtoontranslator.ocr

/**
 * Online translation is allowed only when the current overlay session received
 * an explicit approval. Persisted mode preferences alone never authorize upload.
 */
internal object TranslationModePolicy {
    fun resolve(requestedMode: String, allowOnlineForSession: Boolean): String {
        return if (requestedMode == "online" && allowOnlineForSession) "online" else "offline"
    }
}
