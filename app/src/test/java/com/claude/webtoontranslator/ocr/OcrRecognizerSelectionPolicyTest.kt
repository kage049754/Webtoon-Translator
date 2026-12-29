package com.claude.webtoontranslator.ocr

import org.junit.Assert.assertEquals
import org.junit.Test

class OcrRecognizerSelectionPolicyTest {
    private val all = setOf("latin", "korean", "japanese", "chinese")

    @Test fun automaticFastModeDoesNotLockIntoLatinAfterAnEnglishFrame() {
        assertEquals(all, OcrRecognizerSelectionPolicy.select("fast", "auto", "latin", 2))
        assertEquals(all, OcrRecognizerSelectionPolicy.select("fast", "auto", null, 1))
    }

    @Test fun automaticFastModeRotatesCjkCoverageAlongsideThePreferredScript() {
        val first = OcrRecognizerSelectionPolicy.select("fast", "auto", "japanese", 1)
        val second = OcrRecognizerSelectionPolicy.select("fast", "auto", "japanese", 2)
        assertEquals(setOf("japanese", "latin", "korean"), first)
        assertEquals(setOf("japanese", "latin", "chinese"), second)
    }

    @Test fun explicitLanguageCanUseTheMatchingRecognizerAndPeriodicFullScan() {
        assertEquals(setOf("japanese", "latin"), OcrRecognizerSelectionPolicy.select("fast", "ja", null, 1))
        assertEquals(setOf("latin"), OcrRecognizerSelectionPolicy.select("fast", "en", null, 1))
        assertEquals(all, OcrRecognizerSelectionPolicy.select("fast", "ja", null, 4))
        assertEquals(all, OcrRecognizerSelectionPolicy.select("balanced", "auto", "japanese", 1))
    }
}
