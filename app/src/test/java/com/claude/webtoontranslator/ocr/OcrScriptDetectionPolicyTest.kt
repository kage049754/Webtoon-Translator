package com.claude.webtoontranslator.ocr

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class OcrScriptDetectionPolicyTest {
    @Test fun kanaIdentifiesJapaneseEvenWhenKanjiIsMoreFrequent() {
        assertEquals("japanese", OcrScriptDetectionPolicy.detect("日本語の漫画です"))
        assertEquals("japanese", OcrScriptDetectionPolicy.detect("漢字漢字漢字かな"))
    }

    @Test fun hangulIdentifiesKorean() {
        assertEquals("korean", OcrScriptDetectionPolicy.detect("한국어 웹툰입니다"))
        assertEquals("korean", OcrScriptDetectionPolicy.detect("漢字와 한글"))
    }

    @Test fun hanOnlyTextRemainsChineseBecauseItIsAmbiguous() {
        assertEquals("chinese", OcrScriptDetectionPolicy.detect("你好世界"))
        assertEquals("chinese", OcrScriptDetectionPolicy.detect("漢字漢字"))
    }

    @Test fun devanagariIdentifiesItsOwnRecognizerWithoutAssumingHindiLanguage() {
        assertEquals("devanagari", OcrScriptDetectionPolicy.detect("नमस्ते दुनिया"))
    }

    @Test fun latinTextAndEmptyInputAreHandled() {
        assertEquals("latin", OcrScriptDetectionPolicy.detect("Hello world"))
        assertNull(OcrScriptDetectionPolicy.detect(""))
        assertNull(OcrScriptDetectionPolicy.detect("123!?"))
    }

    @Test fun kanaAndHangulMixedTextPrefersJapaneseForMangaDirection() {
        assertEquals("japanese", OcrScriptDetectionPolicy.detect("こんにちは안녕하세요"))
    }
}
