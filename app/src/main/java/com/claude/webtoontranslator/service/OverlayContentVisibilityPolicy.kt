package com.claude.webtoontranslator.service

/**
 * Prevents translated text from remaining visible when an Android 14+ app-window
 * capture target is completely obscured or otherwise not visible.
 */
internal object OverlayContentVisibilityPolicy {
    fun shouldShowTranslationOverlay(
        isTranslationShowing: Boolean,
        capturedContentVisible: Boolean
    ): Boolean = isTranslationShowing && capturedContentVisible
}
