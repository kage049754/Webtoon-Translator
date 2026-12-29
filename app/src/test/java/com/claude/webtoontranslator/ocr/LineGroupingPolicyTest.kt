package com.claude.webtoontranslator.ocr

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LineGroupingPolicyTest {
    private val line = LineBounds(10, 10, 110, 30)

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
}
