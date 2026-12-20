package com.claude.webtoontranslator.service

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OverlaySessionStartPolicyTest {
    @Test
    fun allowsStartWhenNoCaptureSessionExists() {
        assertFalse(
            OverlaySessionStartPolicy.shouldRejectStart(
                hasActiveProjection = false,
                hasActiveCapture = false
            )
        )
    }

    @Test
    fun rejectsStartWhenProjectionIsAlreadyActive() {
        assertTrue(
            OverlaySessionStartPolicy.shouldRejectStart(
                hasActiveProjection = true,
                hasActiveCapture = false
            )
        )
    }

    @Test
    fun rejectsStartWhenCaptureExists() {
        assertTrue(
            OverlaySessionStartPolicy.shouldRejectStart(
                hasActiveProjection = false,
                hasActiveCapture = true
            )
        )
    }

    @Test
    fun rejectsStartWhenBothResourcesAreActive() {
        assertTrue(
            OverlaySessionStartPolicy.shouldRejectStart(
                hasActiveProjection = true,
                hasActiveCapture = true
            )
        )
    }
}
