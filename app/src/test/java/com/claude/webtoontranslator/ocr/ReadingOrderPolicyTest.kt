package com.claude.webtoontranslator.ocr

import org.junit.Assert.assertEquals
import org.junit.Test

class ReadingOrderPolicyTest {
    @Test fun japaneseMangaReadsRightToLeftWithinTopToBottomRows() {
        val items = listOf(
            ReadingOrderItem("left-top", left = 0, top = 0, bottom = 100),
            ReadingOrderItem("right-top", left = 200, top = 0, bottom = 100),
            ReadingOrderItem("left-bottom", left = 0, top = 120, bottom = 220),
            ReadingOrderItem("right-bottom", left = 200, top = 120, bottom = 220)
        )

        assertEquals(
            listOf("right-top", "left-top", "right-bottom", "left-bottom"),
            ReadingOrderPolicy.sort(items, rightToLeft = true)
        )
    }

    @Test fun koreanWebtoonReadsTopToBottomAndLeftToRight() {
        val items = listOf(
            ReadingOrderItem("lower", left = 0, top = 220, bottom = 320),
            ReadingOrderItem("upper-right", left = 200, top = 0, bottom = 100),
            ReadingOrderItem("upper-left", left = 0, top = 0, bottom = 100)
        )

        assertEquals(
            listOf("upper-left", "upper-right", "lower"),
            ReadingOrderPolicy.sort(items, rightToLeft = false)
        )
    }

    @Test fun leftToRightRowsDoNotReverseTheirItems() {
        val items = listOf(
            ReadingOrderItem("right", left = 200, top = 10, bottom = 90),
            ReadingOrderItem("left", left = 0, top = 0, bottom = 100)
        )

        assertEquals(
            listOf("left", "right"),
            ReadingOrderPolicy.sort(items, rightToLeft = false)
        )
    }

    @Test fun overlappingVerticalBandsStayInTheSameReadingRow() {
        val items = listOf(
            ReadingOrderItem("left", left = 0, top = 0, bottom = 100),
            ReadingOrderItem("right", left = 180, top = 20, bottom = 120),
            ReadingOrderItem("next-row", left = 0, top = 150, bottom = 250)
        )

        assertEquals(
            listOf("left", "right", "next-row"),
            ReadingOrderPolicy.sort(items, rightToLeft = false)
        )
    }

    @Test fun emptyAndSingleItemInputsRemainStable() {
        assertEquals(
            emptyList<String>(),
            ReadingOrderPolicy.sort(
                emptyList<ReadingOrderItem<String>>(),
                rightToLeft = true
            )
        )
        assertEquals(
            listOf("only"),
            ReadingOrderPolicy.sort(
                listOf(ReadingOrderItem("only", left = 10, top = 10, bottom = 30)),
                rightToLeft = true
            )
        )
    }
}
