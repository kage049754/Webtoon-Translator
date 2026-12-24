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

    @Test fun texturedArtworkKeepsTextInsideOriginalOcrRegion() {
        val original = OverlayReplacementBoundsPolicy.Bounds(20f, 20f, 60f, 40f)
        val expanded = OverlayReplacementBoundsPolicy.Bounds(12f, 16f, 68f, 44f)
        val result = OverlayReplacementBoundsPolicy.constrainExpansion(original, expanded, 0.2f)
        assertEquals(original, result)
    }

    @Test fun uncertainGradientAllowsOnlyModestExpansion() {
        val original = OverlayReplacementBoundsPolicy.Bounds(20f, 20f, 60f, 40f)
        val expanded = OverlayReplacementBoundsPolicy.Bounds(12f, 16f, 68f, 44f)
        val result = OverlayReplacementBoundsPolicy.constrainExpansion(original, expanded, 0.66f)
        assertTrue(result.left < original.left && result.left > expanded.left)
        assertTrue(result.right > original.right && result.right < expanded.right)
    }

    @Test fun confidentBubbleGradientKeepsFullNeighborSafeExpansion() {
        val original = OverlayReplacementBoundsPolicy.Bounds(20f, 20f, 60f, 40f)
        val expanded = OverlayReplacementBoundsPolicy.Bounds(12f, 16f, 68f, 44f)
        assertEquals(
            expanded,
            OverlayReplacementBoundsPolicy.constrainExpansion(original, expanded, 0.9f)
        )
    }


}
