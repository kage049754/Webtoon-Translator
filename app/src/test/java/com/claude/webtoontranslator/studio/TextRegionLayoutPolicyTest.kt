package com.claude.webtoontranslator.studio

import org.junit.Assert.assertTrue
import org.junit.Test

class TextRegionLayoutPolicyTest {
    @Test fun fontSizeRemainsWithinReadableBounds() {
        val size = TextRegionLayoutPolicy.fontSizeSp(
            text = "A longer translated speech bubble",
            widthDp = 80f,
            heightDp = 50f,
            fontScale = 1f,
            lineSpacing = 1f,
            vertical = false
        )
        assertTrue(size in 7f..18f)
    }

    @Test fun userFontScaleChangesTheFittedSizeWhenThereIsRoom() {
        val small = TextRegionLayoutPolicy.fontSizeSp(
            "Hi", 120f, 80f, 0.7f, 1f, false
        )
        val large = TextRegionLayoutPolicy.fontSizeSp(
            "Hi", 120f, 80f, 1.4f, 1f, false
        )
        assertTrue(large > small)
    }

    @Test fun verticalTextWrapsIntoColumnsBeforeShrinkingReadableGlyphs() {
        val short = TextRegionLayoutPolicy.fontSizeSp(
            "日本語", 60f, 120f, 1f, 1f, true
        )
        val text = "日本語の縦書き"
        val long = TextRegionLayoutPolicy.fontSizeSp(
            text, 60f, 120f, 1f, 1f, true
        )
        val contentWidth = 56f
        val contentHeight = 118f
        val rowsPerColumn = (contentHeight / long).toInt().coerceAtLeast(1)
        val columns = kotlin.math.ceil(
            text.codePointCount(0, text.length).toFloat() / rowsPerColumn
        ).toInt().coerceAtLeast(1)

        assertTrue(short >= long)
        assertTrue(long >= 7f)
        assertTrue("Long dialogue should continue in another vertical column", columns > 1)
        assertTrue("The measured columns must fit the text region", columns * long * 1.08f <= contentWidth + 0.5f)
    }

    @Test fun veryLongDialogueShrinksBelowTheFormerSixLineClamp() {
        val short = TextRegionLayoutPolicy.fontSizeSp(
            "A short sentence", 90f, 60f, 1f, 1f, false
        )
        val long = TextRegionLayoutPolicy.fontSizeSp(
            "This is a very long translated dialogue that must wrap into many more than six lines without being clipped or covering neighboring artwork. ".repeat(5),
            90f, 60f, 1f, 1f, false
        )
        assertTrue(long < short)
        assertTrue(long >= 4.5f)
    }

    @Test fun tighterLineSpacingDoesNotReduceHorizontalFontSize() {
        val compact = TextRegionLayoutPolicy.fontSizeSp(
            "A sentence that needs wrapping", 90f, 60f, 1f, 0.8f, false
        )
        val loose = TextRegionLayoutPolicy.fontSizeSp(
            "A sentence that needs wrapping", 90f, 60f, 1f, 1.4f, false
        )
        assertTrue(compact >= loose)
    }
}

