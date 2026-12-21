package com.claude.webtoontranslator.studio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ImageCropSelectionPolicyTest {
    @Test
    fun mapsPreviewCoordinatesToSourcePixels() {
        val bounds = ImageCropSelectionPolicy.mapPreviewSelection(
            startX = 20f,
            startY = 30f,
            endX = 120f,
            endY = 90f,
            viewportWidthPx = 200,
            viewportHeightPx = 120,
            imageWidthPixels = 1000,
            imageHeightPixels = 600
        )!!

        assertEquals(100, bounds.left)
        assertEquals(150, bounds.top)
        assertEquals(600, bounds.right)
        assertEquals(450, bounds.bottom)
        assertEquals(500, bounds.width)
        assertEquals(300, bounds.height)
    }

    @Test
    fun supportsDraggingInAnyDirection() {
        val bounds = ImageCropSelectionPolicy.mapPreviewSelection(
            startX = 180f,
            startY = 100f,
            endX = 20f,
            endY = 20f,
            viewportWidthPx = 200,
            viewportHeightPx = 120,
            imageWidthPixels = 1000,
            imageHeightPixels = 600
        )!!

        assertEquals(100, bounds.left)
        assertEquals(100, bounds.top)
        assertEquals(900, bounds.right)
        assertEquals(500, bounds.bottom)
    }

    @Test
    fun clampsSelectionToImageEdges() {
        val bounds = ImageCropSelectionPolicy.mapPreviewSelection(
            startX = -30f,
            startY = -20f,
            endX = 240f,
            endY = 160f,
            viewportWidthPx = 200,
            viewportHeightPx = 120,
            imageWidthPixels = 1000,
            imageHeightPixels = 600
        )!!

        assertEquals(0, bounds.left)
        assertEquals(0, bounds.top)
        assertEquals(1000, bounds.right)
        assertEquals(600, bounds.bottom)
    }

    @Test
    fun rejectsSelectionsSmallerThanMinimumEdge() {
        assertNull(
            ImageCropSelectionPolicy.mapPreviewSelection(
                startX = 10f,
                startY = 10f,
                endX = 12f,
                endY = 100f,
                viewportWidthPx = 200,
                viewportHeightPx = 120,
                imageWidthPixels = 1000,
                imageHeightPixels = 600
            )
        )
    }

    @Test
    fun rejectsNonFiniteDragCoordinates() {
        val invalidCoordinates = listOf(
            Float.NaN to 20f,
            Float.POSITIVE_INFINITY to 20f,
            20f to Float.NEGATIVE_INFINITY
        )

        invalidCoordinates.forEach { (startX, endX) ->
            assertNull(
                ImageCropSelectionPolicy.mapPreviewSelection(
                    startX = startX,
                    startY = 10f,
                    endX = endX,
                    endY = 100f,
                    viewportWidthPx = 200,
                    viewportHeightPx = 120,
                    imageWidthPixels = 1000,
                    imageHeightPixels = 600
                )
            )
        }
    }

    @Test
    fun acceptsCropExactlyAtTheMinimumSourcePixelEdge() {
        val bounds = ImageCropSelectionPolicy.mapPreviewSelection(
            startX = 0f,
            startY = 0f,
            endX = 24f,
            endY = 24f,
            viewportWidthPx = 100,
            viewportHeightPx = 100,
            imageWidthPixels = 100,
            imageHeightPixels = 100
        )

        assertEquals(24, bounds?.width)
        assertEquals(24, bounds?.height)
    }

    @Test
    fun rejectsInvalidViewportOrImageDimensions() {
        assertNull(
            ImageCropSelectionPolicy.mapPreviewSelection(
                startX = 0f,
                startY = 0f,
                endX = 100f,
                endY = 100f,
                viewportWidthPx = 0,
                viewportHeightPx = 120,
                imageWidthPixels = 1000,
                imageHeightPixels = 600
            )
        )
    }
}
