package com.claude.webtoontranslator.ocr

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LineGroupingPolicyTest {
    private val line = LineBounds(10, 10, 110, 30)
    private val verticalColumn = LineBounds(100, 10, 120, 110)

    @Test fun joinsAlignedNearbyLines() {
        assertTrue(LineGroupingPolicy.canJoin(line, LineBounds(25, 35, 95, 55)))
    }

    @Test fun joinsShortLeftAlignedLinesWithinTheSameBubble() {
        assertTrue(LineGroupingPolicy.canJoin(line, LineBounds(10, 35, 40, 55)))
    }

    @Test fun separatesNeighboringBubblesAndDistantLines() {
        assertFalse(LineGroupingPolicy.canJoin(line, LineBounds(115, 12, 215, 32)))
        assertFalse(LineGroupingPolicy.canJoin(line, LineBounds(10, 65, 110, 85)))
        assertFalse(LineGroupingPolicy.canJoin(line, LineBounds(10, 10, 110, 30)))
    }

    @Test fun rejectsNarrowOffCenterLinesThatLikelyBelongToAnotherBubble() {
        assertFalse(LineGroupingPolicy.canJoin(line, LineBounds(95, 35, 115, 55)))
    }

    @Test fun rejectsVeryDifferentTextSizes() {
        assertFalse(LineGroupingPolicy.canJoin(line, LineBounds(10, 35, 110, 90)))
    }

    @Test fun detectsTallNarrowVerticalColumns() {
        assertEquals(WritingOrientation.VERTICAL, LineGroupingPolicy.orientationOf(verticalColumn))
        assertEquals(WritingOrientation.HORIZONTAL, LineGroupingPolicy.orientationOf(line))
    }

    @Test fun joinsAdjacentVerticalColumnsFromRightToLeft() {
        val nextColumn = LineBounds(75, 15, 95, 105)
        assertTrue(LineGroupingPolicy.canJoin(verticalColumn, nextColumn))
        assertEquals(-100, LineGroupingPolicy.readingOrderX(verticalColumn, WritingOrientation.VERTICAL))
    }

    @Test fun keepsDistantVerticalBubblesSeparate() {
        assertFalse(LineGroupingPolicy.canJoin(verticalColumn, LineBounds(45, 10, 65, 110)))
    }

    @Test fun rejectsVerticalColumnsInTheWrongReadingDirection() {
        assertFalse(LineGroupingPolicy.canJoin(verticalColumn, LineBounds(125, 10, 145, 110)))
    }

    @Test fun rejectsVerticalColumnsWithInsufficientVerticalOverlap() {
        assertFalse(LineGroupingPolicy.canJoin(verticalColumn, LineBounds(75, 90, 95, 190)))
    }

    @Test fun doesNotMixHorizontalRowsAndVerticalColumns() {
        assertFalse(LineGroupingPolicy.canJoin(
            verticalColumn,
            LineBounds(75, 35, 95, 55),
            WritingOrientation.VERTICAL
        ))
    }

    @Test fun horizontalReadingOrderRemainsLeftToRight() {
        assertEquals(10, LineGroupingPolicy.readingOrderX(line, WritingOrientation.HORIZONTAL))
    }
}
