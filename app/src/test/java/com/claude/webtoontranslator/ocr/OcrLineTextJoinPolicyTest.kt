package com.claude.webtoontranslator.ocr

import org.junit.Assert.assertEquals
import org.junit.Test

class OcrLineTextJoinPolicyTest {
    @Test fun japaneseAndChineseLinesJoinWithoutArtificialSpaces() {
        assertEquals("私は学生です", OcrLineTextJoinPolicy.join(listOf("私", "は", "学生です"), "japanese"))
        assertEquals("你好世界", OcrLineTextJoinPolicy.join(listOf("你好", "世界"), "chinese"))
    }

    @Test fun latinAndKoreanLinesKeepWordSeparators() {
        assertEquals("Hello world", OcrLineTextJoinPolicy.join(listOf("Hello", "world"), "latin"))
        assertEquals("안녕 하세요", OcrLineTextJoinPolicy.join(listOf("안녕", "하세요"), "korean"))
    }
}
