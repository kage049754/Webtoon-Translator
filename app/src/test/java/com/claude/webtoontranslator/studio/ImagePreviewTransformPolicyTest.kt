package com.claude.webtoontranslator.studio

import org.junit.Assert.assertEquals
import org.junit.Test

class ImagePreviewTransformPolicyTest {
    @Test
    fun zoomIsClampedToFourTimes() {
        val result = ImagePreviewTransformPolicy.applyGesture(
            current = ImagePreviewTransform(scale = 3f),
            panX = 0f,
            panY = 0f,
            zoomFactor = 2f,
            viewportWidthPx = 400,
            viewportHeightPx = 200
        )

        assertEquals(4f, result.scale, 0f)
    }

    @Test
    fun returningToOneTimesResetsPan() {
        val result = ImagePreviewTransformPolicy.applyGesture(
            current = ImagePreviewTransform(scale = 2f, translationX = 80f, translationY = -40f),
            panX = 0f,
            panY = 0f,
            zoomFactor = 0.5f,
            viewportWidthPx = 400,
            viewportHeightPx = 200
        )

        assertEquals(ImagePreviewTransform(), result)
    }

    @Test
    fun panIsBoundedByTheScaledViewport() {
        val result = ImagePreviewTransformPolicy.applyGesture(
            current = ImagePreviewTransform(scale = 2f),
            panX = 900f,
            panY = -900f,
            zoomFactor = 1f,
            viewportWidthPx = 400,
            viewportHeightPx = 200
        )

        assertEquals(2f, result.scale, 0f)
        assertEquals(200f, result.translationX, 0f)
        assertEquals(-100f, result.translationY, 0f)
    }

    @Test
    fun zoomOutButtonUsesTheSameBoundsAsPinchGesture() {
        val result = ImagePreviewTransformPolicy.zoomBy(
            current = ImagePreviewTransform(scale = 1.5f, translationX = 30f),
            factor = 0.5f,
            viewportWidthPx = 400,
            viewportHeightPx = 200
        )

        assertEquals(1f, result.scale, 0f)
        assertEquals(0f, result.translationX, 0f)
        assertEquals(0f, result.translationY, 0f)
    }

    @Test
    fun zeroSizedViewportNeverCreatesInvalidOffsets() {
        val result = ImagePreviewTransformPolicy.applyGesture(
            current = ImagePreviewTransform(),
            panX = 100f,
            panY = 100f,
            zoomFactor = 2f,
            viewportWidthPx = 0,
            viewportHeightPx = 0
        )

        assertEquals(2f, result.scale, 0f)
        assertEquals(0f, result.translationX, 0f)
        assertEquals(0f, result.translationY, 0f)
    }

    @Test
    fun resetReturnsDefaultTransform() {
        assertEquals(
            ImagePreviewTransform(),
            ImagePreviewTransformPolicy.reset()
        )
    }
}
