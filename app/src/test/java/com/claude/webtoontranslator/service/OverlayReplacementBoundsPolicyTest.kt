package com.claude.webtoontranslator.service

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class OverlayReplacementBoundsPolicyTest {
    @Test fun expandedPatchStaysInsideViewBounds() {
        val result = OverlayReplacementBoundsPolicy.expand(
            box = OverlayReplacementBoundsPolicy.Bounds(0f, 0f, 30f, 20f),
            neighbors = emptyList(),
            viewWidth = 100f,
            viewHeight = 80f
        )

        assertTrue(result.left >= 0f)
        assertTrue(result.top >= 0f)
        assertTrue(result.right <= 100f)
        assertTrue(result.bottom <= 80f)
        assertEquals(0f, result.left, 0f)
        assertEquals(0f, result.top, 0f)
    }

    @Test fun sideBySideNeighborConstrainsHorizontalExpansion() {
        val result = OverlayReplacementBoundsPolicy.expand(
            box = OverlayReplacementBoundsPolicy.Bounds(20f, 20f, 60f, 40f),
            neighbors = listOf(
                OverlayReplacementBoundsPolicy.Bounds(70f, 22f, 110f, 42f)
            ),
            viewWidth = 120f,
            viewHeight = 80f
        )

        assertTrue("Patch must leave a gap before adjacent text", result.right <= 66f)
        assertEquals(60f, result.left.coerceAtLeast(20f), 0f)
    }

    @Test fun stackedNeighborConstrainsVerticalExpansion() {
        val result = OverlayReplacementBoundsPolicy.expand(
            box = OverlayReplacementBoundsPolicy.Bounds(20f, 20f, 60f, 40f),
            neighbors = listOf(
                OverlayReplacementBoundsPolicy.Bounds(22f, 48f, 58f, 70f)
            ),
            viewWidth = 120f,
            viewHeight = 80f
        )

        assertTrue("Patch must leave a gap before the next row", result.bottom <= 44f)
    }

    @Test fun overlappingNeighborDoesNotShrinkOriginalOcrBounds() {
        val box = OverlayReplacementBoundsPolicy.Bounds(20f, 20f, 60f, 40f)
        val result = OverlayReplacementBoundsPolicy.expand(
            box = box,
            neighbors = listOf(
                OverlayReplacementBoundsPolicy.Bounds(45f, 25f, 80f, 50f)
            ),
            viewWidth = 120f,
            viewHeight = 80f
        )

        assertTrue(result.left <= box.left)
        assertTrue(result.top <= box.top)
        assertTrue(result.right >= box.right)
        assertTrue(result.bottom >= box.bottom)
    }
}
