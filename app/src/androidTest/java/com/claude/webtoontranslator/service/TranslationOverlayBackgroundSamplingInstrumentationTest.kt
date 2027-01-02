package com.claude.webtoontranslator.service

import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.Rect
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class TranslationOverlayBackgroundSamplingInstrumentationTest {
    @Test
    fun detectsSinglePixelInkBetweenLegacyPerimeterSamplePositions() {
        val bitmap = Bitmap.createBitmap(100, 100, Bitmap.Config.ARGB_8888)
        try {
            bitmap.eraseColor(Color.WHITE)
            // For this region, the legacy five-point sampler checked x=38,44,50,56,62.
            // The one-pixel contour at x=42 sat between those positions and was missed.
            bitmap.setPixel(42, 38, Color.BLACK)

            val sample = TranslationOverlayView.sampleBackground(
                bitmap = bitmap,
                box = Rect(40, 40, 60, 60)
            )

            assertTrue(
                "Dense edge sampling must detect the isolated ink contour",
                sample.confidence < 0.55f
            )
            assertEquals(0f, BackgroundPatchPolicy.opacity(sample.confidence), 0.001f)
        } finally {
            bitmap.recycle()
        }
    }

    @Test
    fun denseSamplingKeepsSmoothBackgroundGradientEligible() {
        val bitmap = Bitmap.createBitmap(100, 100, Bitmap.Config.ARGB_8888)
        try {
            for (y in 0 until bitmap.height) {
                val shade = (40 + y * 1.5f).toInt().coerceIn(0, 255)
                val color = Color.rgb(shade, shade, shade)
                for (x in 0 until bitmap.width) bitmap.setPixel(x, y, color)
            }

            val sample = TranslationOverlayView.sampleBackground(
                bitmap = bitmap,
                box = Rect(40, 40, 60, 60)
            )

            assertTrue("Smooth gradient should remain reconstructable", sample.confidence > 0.9f)
            assertEquals(0.96f, BackgroundPatchPolicy.opacity(sample.confidence), 0.001f)
        } finally {
            bitmap.recycle()
        }
    }
}
