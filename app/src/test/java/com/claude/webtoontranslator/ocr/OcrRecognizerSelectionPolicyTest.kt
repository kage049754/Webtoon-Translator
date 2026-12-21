package com.claude.webtoontranslator.ocr

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OcrRecognizerSelectionPolicyTest {
    private val allRecognizers = listOf("latin", "korean", "japanese", "chinese", "devanagari")

    @Test fun fastModePrioritizesPreviousJapaneseOrKoreanScriptAndLatin() {
        assertEquals(
            listOf("japanese", "latin"),
            OcrRecognizerSelectionPolicy.selectRecognizerNames("fast", "japanese", allRecognizers)
        )
        assertEquals(
            listOf("korean", "latin"),
            OcrRecognizerSelectionPolicy.selectRecognizerNames("fast", "korean", allRecognizers)
        )
    }

    @Test fun fastModePrioritizesDevanagariWithLatinFallback() {
        assertEquals(listOf("devanagari", "latin"), OcrRecognizerSelectionPolicy.selectRecognizerNames("fast", "devanagari", allRecognizers))
        assertEquals(listOf("devanagari", "latin"), OcrRecognizerSelectionPolicy.recognizersToKeep("fast", "devanagari", allRecognizers))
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

    @Test fun chineseKeepsFullCoverageBecauseHanCharactersAreAmbiguous() {
        assertEquals(
            allRecognizers,
            OcrRecognizerSelectionPolicy.selectRecognizerNames("fast", "chinese", allRecognizers)
        )
        assertFalse(OcrRecognizerSelectionPolicy.shouldFallback("fast", "chinese", "你好世界"))
    }

    @Test fun fullAndLegacyModesKeepFullRecognizerCoverage() {
        assertEquals(
            allRecognizers,
            OcrRecognizerSelectionPolicy.selectRecognizerNames("full", "korean", allRecognizers)
        )
        assertEquals(
            allRecognizers,
            OcrRecognizerSelectionPolicy.selectRecognizerNames("balanced", "korean", allRecognizers)
        )
    }

    @Test fun fastModeRetainsOnlyThePreferredJapaneseOrKoreanClientAndLatin() {
        assertEquals(
            listOf("japanese", "latin"),
            OcrRecognizerSelectionPolicy.recognizersToKeep("fast", "japanese", allRecognizers)
        )
        assertEquals(
            listOf("korean", "latin"),
            OcrRecognizerSelectionPolicy.recognizersToKeep("fast", "korean", allRecognizers)
        )
    }

    @Test fun fullChineseAndUnknownModesRetainAllClients() {
        assertEquals(
            allRecognizers,
            OcrRecognizerSelectionPolicy.recognizersToKeep("full", "japanese", allRecognizers)
        )
        assertEquals(
            allRecognizers,
            OcrRecognizerSelectionPolicy.recognizersToKeep("fast", "chinese", allRecognizers)
        )
        assertEquals(
            allRecognizers,
            OcrRecognizerSelectionPolicy.recognizersToKeep("fast", null, allRecognizers)
        )
        assertEquals(
            allRecognizers,
            OcrRecognizerSelectionPolicy.recognizersToKeep("fast", "latin", allRecognizers)
        )
    }

    @Test fun fastModeFallsBackWhenDevanagariIsNotFoundOrPageChangesScript() {
        assertTrue(OcrRecognizerSelectionPolicy.shouldFallback("fast", "devanagari", ""))
        assertTrue(OcrRecognizerSelectionPolicy.shouldFallback("fast", "devanagari", "こんにちは"))
        assertFalse(OcrRecognizerSelectionPolicy.shouldFallback("fast", "devanagari", "नमस्ते"))
    }

    @Test fun fastModeFallsBackWhenDevanagariPageAlsoContainsHanText() {
        assertTrue(
            OcrRecognizerSelectionPolicy.shouldFallback(
                "fast", "devanagari", "नमस्ते你好"
            )
        )
    }

    @Test fun fastModeFallsBackWhenDevanagariAppearsOnJapaneseOrKoreanPage() {
        assertTrue(OcrRecognizerSelectionPolicy.shouldFallback("fast", "japanese", "こんにちはनमस्ते"))
        assertTrue(OcrRecognizerSelectionPolicy.shouldFallback("fast", "korean", "안녕하세요नमस्ते"))
    }

    @Test fun fastModeFallsBackWhenNoScriptCanBeIdentified() {
        assertTrue(OcrRecognizerSelectionPolicy.shouldFallback("fast", "korean", ""))
    }

    @Test fun fastModeFallsBackWhenThePageChangesScript() {
        assertTrue(OcrRecognizerSelectionPolicy.shouldFallback("fast", "korean", "今日は"))
        assertTrue(OcrRecognizerSelectionPolicy.shouldFallback("fast", "japanese", "안녕하세요"))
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
        assertFalse(OcrRecognizerSelectionPolicy.shouldFallback("fast", "japanese", "今日は世界"))
    }

    @Test fun nonFastModesNeverNeedTheFastModeFallback() {
        assertFalse(OcrRecognizerSelectionPolicy.shouldFallback("full", "korean", "今日は"))
        assertFalse(OcrRecognizerSelectionPolicy.shouldFallback("balanced", "korean", "今日は"))
        assertFalse(OcrRecognizerSelectionPolicy.shouldFallback("quality", "japanese", ""))
    }
}
