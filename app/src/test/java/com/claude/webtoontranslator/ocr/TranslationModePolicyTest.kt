package com.claude.webtoontranslator.ocr

import org.junit.Assert.assertEquals
import org.junit.Test

class TranslationModePolicyTest {
    @Test fun onlinePreferenceWithoutSessionApprovalStaysOffline() {
        assertEquals("offline", TranslationModePolicy.resolve("online", false))
    }

    @Test fun onlineRequiresApprovalForTheCurrentSession() {
        assertEquals("online", TranslationModePolicy.resolve("online", true))
    }

    @Test fun offlinePreferenceCannotBePromotedByApproval() {
        assertEquals("offline", TranslationModePolicy.resolve("offline", true))
    }

    @Test fun unknownModeDefaultsToOffline() {
        assertEquals("offline", TranslationModePolicy.resolve("unknown", true))
    }
}
