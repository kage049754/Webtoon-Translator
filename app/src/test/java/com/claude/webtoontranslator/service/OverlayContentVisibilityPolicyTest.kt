package com.claude.webtoontranslator.service

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OverlayContentVisibilityPolicyTest {
    @Test
    fun showsTranslationWhenCaptureTargetAndTranslationAreVisible() {
        assertTrue(
            OverlayContentVisibilityPolicy.shouldShowTranslationOverlay(
                isTranslationShowing = true,
                capturedContentVisible = true
            )
        )
    }

    @Test
    fun hidesTranslationWhenCapturedAppWindowIsNotVisible() {
        assertFalse(
            OverlayContentVisibilityPolicy.shouldShowTranslationOverlay(
                isTranslationShowing = true,
                capturedContentVisible = false
            )
        )
    }

    @Test
    fun doesNotShowTranslationWhenNoTranslationExists() {
        assertFalse(
            OverlayContentVisibilityPolicy.shouldShowTranslationOverlay(
                isTranslationShowing = false,
                capturedContentVisible = true
            )
        )
    }

    @Test
    fun hidesTranslationWhenNeitherStateIsVisible() {
        assertFalse(
            OverlayContentVisibilityPolicy.shouldShowTranslationOverlay(
                isTranslationShowing = false,
                capturedContentVisible = false
            )
        )
    }
}
