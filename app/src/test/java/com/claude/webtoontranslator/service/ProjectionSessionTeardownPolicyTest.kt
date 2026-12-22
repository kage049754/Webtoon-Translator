package com.claude.webtoontranslator.service

import org.junit.Assert.assertEquals
import org.junit.Test

class ProjectionSessionTeardownPolicyTest {
    @Test
    fun cancelsSessionWorkBeforeReleasingCaptureAndClearingSessionState() {
        val events = mutableListOf<String>()

        ProjectionSessionTeardownPolicy.teardown(
            cancelSessionWork = { events += "cancel" },
            releaseCaptureResources = { events += "release-capture" },
            clearOverlay = { events += "clear-overlay" },
            removeAreaSelector = { events += "remove-selector" },
            resetSessionConsent = { events += "reset-consent" },
            stopService = { events += "stop-service" }
        )

        assertEquals(
            listOf(
                "cancel",
                "release-capture",
                "clear-overlay",
                "remove-selector",
                "reset-consent",
                "stop-service"
            ),
            events
        )
    }

    @Test
    fun continuesBestEffortTeardownWhenOneStepThrows() {
        val events = mutableListOf<String>()

        ProjectionSessionTeardownPolicy.teardown(
            cancelSessionWork = {
                events += "cancel"
                error("Cancellation callback failed")
            },
            releaseCaptureResources = { events += "release-capture" },
            clearOverlay = {
                events += "clear-overlay"
                error("Overlay was already detached")
            },
            removeAreaSelector = { events += "remove-selector" },
            resetSessionConsent = { events += "reset-consent" },
            stopService = { events += "stop-service" }
        )

        assertEquals(
            listOf(
                "cancel",
                "release-capture",
                "clear-overlay",
                "remove-selector",
                "reset-consent",
                "stop-service"
            ),
            events
        )
    }
}
