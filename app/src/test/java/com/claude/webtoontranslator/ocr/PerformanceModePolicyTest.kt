package com.claude.webtoontranslator.ocr

import org.junit.Assert.assertEquals
import org.junit.Test

class PerformanceModePolicyTest {
    @Test fun missingPreferenceDefaultsToFast() {
        assertEquals("fast", PerformanceModePolicy.resolve(null))
    }

    @Test fun fastPreferenceRemainsFastRegardlessOfCase() {
        assertEquals("fast", PerformanceModePolicy.resolve("fast"))
        assertEquals("fast", PerformanceModePolicy.resolve("FAST"))
    }

    @Test fun fullAndLegacyPreferencesKeepFullCoverage() {
        assertEquals("full", PerformanceModePolicy.resolve("full"))
        assertEquals("full", PerformanceModePolicy.resolve("balanced"))
        assertEquals("full", PerformanceModePolicy.resolve("quality"))
        assertEquals("full", PerformanceModePolicy.resolve("unknown"))
    }
}
