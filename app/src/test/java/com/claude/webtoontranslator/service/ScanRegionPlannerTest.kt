package com.claude.webtoontranslator.service

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ScanRegionPlannerTest {
    @Test fun expandsIntersectingBubblesAndRetainsOthers() {
        val bounds = FrameRegion(100, 200, 1100, 1200)
        val bubbles = listOf(
            FrameRegion(140, 240, 250, 300),
            FrameRegion(240, 290, 330, 350),
            FrameRegion(700, 800, 800, 860)
        )
        val plan = ScanRegionPlanner.plan(bounds, FrameRegion(50, 50, 100, 90), bubbles)
        assertEquals(FrameRegion(140, 240, 330, 350), plan.crop)
        assertEquals(listOf(2), plan.retainedIndices)
    }

    @Test fun largeChangesUseFullScan() {
        val plan = ScanRegionPlanner.plan(FrameRegion(0, 0, 100, 100), FrameRegion(0, 0, 90, 90), emptyList())
        assertNull(plan.crop)
        assertEquals(emptyList<Int>(), plan.retainedIndices)
    }
}
