package com.claude.webtoontranslator.ocr

import org.junit.Assert.assertTrue
import org.junit.Test

class OcrCandidateScorerTest {
    @Test fun favorsMatchingScriptOverLongerNoise() {
        assertTrue(OcrCandidateScorer.score("안녕하세요", "korean") >
            OcrCandidateScorer.score("aabbccdd", "latin"))
    }

    @Test fun respectsExplicitScriptWhenCandidatesAreOtherwiseEqual() {
        assertTrue(OcrCandidateScorer.score("你好", "chinese", "chinese") >
            OcrCandidateScorer.score("你好", "japanese", "chinese"))
    }

    @Test fun rejectsSymbolOnlyCandidates() {
        assertTrue(OcrCandidateScorer.score("!!!", "latin") == 0)
    }
}
