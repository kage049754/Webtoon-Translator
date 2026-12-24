package com.claude.webtoontranslator.ocr

import android.graphics.Rect
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TextRegionSegmentationPolicyTest {
    @Test fun identifiesTallCjkRegionsAsVerticalAndWideRegionsAsHorizontal() {
        assertEquals(
            TextWritingMode.VERTICAL,
            TextRegionSegmentationPolicy.detectWritingMode("縦書き", Rect(10, 0, 30, 100))
        )
        assertEquals(
            TextWritingMode.HORIZONTAL,
            TextRegionSegmentationPolicy.detectWritingMode("Hello", Rect(0, 0, 100, 20))
        )
        assertEquals(
            TextWritingMode.HORIZONTAL,
            TextRegionSegmentationPolicy.detectWritingMode("漢字", Rect(0, 0, 100, 20))
        )
    }

    @Test fun mergesNearbyHorizontalLinesButKeepsDistantBubblesSeparate() {
        val merged = TextRegionSegmentationPolicy.mergeNearbyLines(
            listOf(
                TextRegionSegmentationPolicy.Region("Hello", Rect(10, 10, 90, 30), 0.9f),
                TextRegionSegmentationPolicy.Region("there", Rect(12, 32, 88, 52), 0.8f),
                TextRegionSegmentationPolicy.Region("Other", Rect(150, 150, 230, 170), 0.9f)
            )
        )

        assertEquals(2, merged.size)
        assertEquals("Hello there", merged.first().text)
        assertEquals(Rect(10, 10, 90, 52), merged.first().bounds)
        assertEquals(0.85f, merged.first().confidence, 0.001f)
    }

    @Test fun mergesVerticalColumnsInRightToLeftColumnOrder() {
        val merged = TextRegionSegmentationPolicy.mergeNearbyLines(
            listOf(
                TextRegionSegmentationPolicy.Region(
                    "左", Rect(50, 0, 70, 60), 0.8f, TextWritingMode.VERTICAL
                ),
                TextRegionSegmentationPolicy.Region(
                    "下", Rect(80, 32, 100, 60), 0.9f, TextWritingMode.VERTICAL
                ),
                TextRegionSegmentationPolicy.Region(
                    "上", Rect(80, 0, 100, 30), 0.9f, TextWritingMode.VERTICAL
                )
            )
        )

        assertEquals(1, merged.size)
        assertEquals("上下左", merged.single().text)
        assertEquals(TextWritingMode.VERTICAL, merged.single().writingMode)
    }

    @Test fun neverMergesDifferentWritingOrientations() {
        val merged = TextRegionSegmentationPolicy.mergeNearbyLines(
            listOf(
                TextRegionSegmentationPolicy.Region(
                    "縦", Rect(10, 0, 30, 80), 0.9f, TextWritingMode.VERTICAL
                ),
                TextRegionSegmentationPolicy.Region(
                    "horizontal", Rect(32, 0, 100, 20), 0.9f, TextWritingMode.HORIZONTAL
                )
            )
        )

        assertEquals(2, merged.size)
    }

    @Test fun longChainsRemainBoundedToSeedRegionScale() {
        val lines = (0..12).map { index ->
            TextRegionSegmentationPolicy.Region(
                "line$index",
                Rect(0, index * 22, 80, index * 22 + 20),
                0.8f
            )
        }

        val merged = TextRegionSegmentationPolicy.mergeNearbyLines(lines)
        assertTrue(merged.size > 1)
        assertEquals(lines.size, merged.sumOf { it.text.split(" ").size })
    }
}
