package com.claude.webtoontranslator.studio

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StudioDismissPolicyTest {
    @Test
    fun allowsDismissalWhenStudioIsIdle() {
        assertTrue(StudioDismissPolicy.canDismiss(isBusy = false))
    }

    @Test
    fun blocksDismissalWhileImportOrTranslationIsActive() {
        assertFalse(StudioDismissPolicy.canDismiss(isBusy = true))
    }
}
