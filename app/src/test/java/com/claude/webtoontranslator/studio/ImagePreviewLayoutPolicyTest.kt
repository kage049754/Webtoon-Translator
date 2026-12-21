package com.claude.webtoontranslator.studio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ImagePreviewLayoutPolicyTest {
    @Test
    fun wideImageFitsByWidthAndPreservesAspectRatio() {
        val layout = ImagePreviewLayoutPolicy.fit(
            imageWidthPixels = 2400,
            imageHeightPixels = 1200,
            availableWidthDp = 360f,
            availableHeightDp = 320f
        )

        assertEquals(360f, layout.widthDp, 0.001f)
        assertEquals(180f, layout.heightDp, 0.001f)
        assertEquals(0.15f, layout.dpPerPixel, 0.0001f)
    }

    @Test
    fun tallImageFitsByHeightAndPreservesAspectRatio() {
        val layout = ImagePreviewLayoutPolicy.fit(
            imageWidthPixels = 1000,
            imageHeightPixels = 3000,
            availableWidthDp = 360f,
            availableHeightDp = 300f
        )

        assertEquals(100f, layout.widthDp, 0.001f)
        assertEquals(300f, layout.heightDp, 0.001f)
        assertEquals(0.1f, layout.dpPerPixel, 0.0001f)
    }

    @Test
    fun mapsOcrBoundsIntoDpCoordinates() {
        val mapped = ImagePreviewLayoutPolicy.mapBounds(
            left = 100,
            top = 200,
            right = 500,
            bottom = 400,
            imageWidthPixels = 1000,
            imageHeightPixels = 1000,
            dpPerPixel = 0.2f
        )!!

        assertEquals(20f, mapped.leftDp, 0.001f)
        assertEquals(40f, mapped.topDp, 0.001f)
        assertEquals(80f, mapped.widthDp, 0.001f)
        assertEquals(40f, mapped.heightDp, 0.001f)
    }

    @Test
    fun clipsOcrBoundsToOriginalArtwork() {
        val mapped = ImagePreviewLayoutPolicy.mapBounds(
            left = -20,
            top = 10,
            right = 120,
            bottom = 150,
            imageWidthPixels = 100,
            imageHeightPixels = 100,
            dpPerPixel = 0.5f
        )!!

        assertEquals(0f, mapped.leftDp, 0.001f)
        assertEquals(5f, mapped.topDp, 0.001f)
        assertEquals(50f, mapped.widthDp, 0.001f)
        assertEquals(45f, mapped.heightDp, 0.001f)
    }

    @Test
    fun rejectsEmptyOrOutOfBoundsOcrRectangles() {
        assertNull(
            ImagePreviewLayoutPolicy.mapBounds(
                left = 30,
                top = 40,
                right = 30,
                bottom = 80,
                imageWidthPixels = 100,
                imageHeightPixels = 100,
                dpPerPixel = 0.5f
            )
        )
        assertNull(
            ImagePreviewLayoutPolicy.mapBounds(
                left = 140,
                top = 140,
                right = 180,
                bottom = 180,
                imageWidthPixels = 100,
                imageHeightPixels = 100,
                dpPerPixel = 0.5f
            )
        )
    }
}
