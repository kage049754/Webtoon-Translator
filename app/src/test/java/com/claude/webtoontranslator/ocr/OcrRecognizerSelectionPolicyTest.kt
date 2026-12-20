package com.claude.webtoontranslator.ocr

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OcrRecognizerSelectionPolicyTest {
    private val allRecognizers = listOf("latin", "korean", "japanese", "chinese")

    @Test fun fastModePrioritizesPreviousCjkScriptAndLatin() {
        assertEquals(
            listOf("japanese", "latin"),
            OcrRecognizerSelectionPolicy.selectRecognizerNames("fast", "japanese", allRecognizers)
        )
    }

    @Test fun fastModeUsesAllRecognizersBeforeAScriptIsKnown() {
        assertEquals(
            allRecognizers,
            OcrRecognizerSelectionPolicy.selectRecognizerNames("fast", null, allRecognizers)
        )
        assertEquals(
            allRecognizers,
            OcrRecognizerSelectionPolicy.selectRecognizerNames("fast", "latin", allRecognizers)
        )
    }

    @Test fun balancedAndQualityModesKeepFullRecognizerCoverage() {
        assertEquals(
            allRecognizers,
            OcrRecognizerSelectionPolicy.selectRecognizerNames("balanced", "korean", allRecognizers)
        )
        assertEquals(
            allRecognizers,
            OcrRecognizerSelectionPolicy.selectRecognizerNames("quality", "korean", allRecognizers)
        )
    }

    @Test fun fastModeFallsBackWhenNoScriptCanBeIdentified() {
        assertTrue(OcrRecognizerSelectionPolicy.shouldFallback("fast", "korean", ""))
    }

    @Test fun fastModeFallsBackWhenThePageChangesScript() {
        assertTrue(OcrRecognizerSelectionPolicy.shouldFallback("fast", "korean", "今日は"))
        assertTrue(OcrRecognizerSelectionPolicy.shouldFallback("fast", "japanese", "안녕하세요"))
        assertTrue(OcrRecognizerSelectionPolicy.shouldFallback("fast", "chinese", "こんにちは"))
    }

    @Test fun fastModeFallsBackForMixedJapaneseAndKoreanText() {
        assertTrue(
            OcrRecognizerSelectionPolicy.shouldFallback(
                "fast", "japanese", "こんにちは안녕하세요"
            )
        )
        assertTrue(
            OcrRecognizerSelectionPolicy.shouldFallback(
                "fast", "korean", "안녕하세요こんにちは"
            )
        )
    }

    @Test fun fastModeAvoidsFallbackWhenThePreferredScriptIsDetected() {
        assertFalse(OcrRecognizerSelectionPolicy.shouldFallback("fast", "korean", "안녕하세요"))
        assertFalse(OcrRecognizerSelectionPolicy.shouldFallback("fast", "japanese", "こんにちは"))
        assertFalse(OcrRecognizerSelectionPolicy.shouldFallback("fast", "chinese", "你好世界"))
        assertFalse(OcrRecognizerSelectionPolicy.shouldFallback("fast", "japanese", "今日は世界"))
    }

    @Test fun nonFastModesNeverNeedTheFastModeFallback() {
        assertFalse(OcrRecognizerSelectionPolicy.shouldFallback("balanced", "korean", "今日は"))
        assertFalse(OcrRecognizerSelectionPolicy.shouldFallback("quality", "japanese", ""))
    }
}
