package com.claude.webtoontranslator.service

/**
 * Orders best-effort teardown after Android or the user ends a MediaProjection.
 *
 * Session work is cancelled before capture resources are retired so in-flight
 * OCR, translation, and cancellable provider IO cannot outlive the projection.
 */
internal object ProjectionSessionTeardownPolicy {
    fun teardown(
        cancelSessionWork: () -> Unit,
        releaseCaptureResources: () -> Unit,
        clearOverlay: () -> Unit,
        removeAreaSelector: () -> Unit,
        resetSessionConsent: () -> Unit,
        stopService: () -> Unit
    ) {
        listOf(
            cancelSessionWork,
            releaseCaptureResources,
            clearOverlay,
            removeAreaSelector,
            resetSessionConsent,
            stopService
        ).forEach { action ->
            runCatching(action)
        }
    }
}
