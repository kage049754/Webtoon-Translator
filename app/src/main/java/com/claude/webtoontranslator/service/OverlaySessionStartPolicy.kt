package com.claude.webtoontranslator.service

/**
 * Prevents a repeated start command from replacing an active MediaProjection
 * or changing the explicit consent attached to the current translation session.
 */
internal object OverlaySessionStartPolicy {
    fun shouldRejectStart(
        hasActiveProjection: Boolean,
        hasActiveCapture: Boolean
    ): Boolean = hasActiveProjection || hasActiveCapture
}
