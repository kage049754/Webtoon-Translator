package com.claude.webtoontranslator.ocr

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TextRegionSegmentationPolicyTest {
    private fun bounds(left: Int, top: Int, right: Int, bottom: Int) =
        TextRegionSegmentationPolicy.Bounds(left, top, right, bottom)

    @Test fun identifiesTallCjkRegionsAsVerticalAndWideRegionsAsHorizontal() {
        assertEquals(
            TextWritingMode.VERTICAL,
            TextRegionSegmentationPolicy.detectWritingMode("縦書き", bounds(10, 0, 30, 100))
        )
        assertEquals(
            TextWritingMode.HORIZONTAL,
            TextRegionSegmentationPolicy.detectWritingMode("Hello", bounds(0, 0, 100, 20))
        )
        assertEquals(
            TextWritingMode.HORIZONTAL,
            TextRegionSegmentationPolicy.detectWritingMode("漢字", bounds(0, 0, 100, 20))
        )
    }

    @Test fun mergesNearbyHorizontalLinesButKeepsDistantBubblesSeparate() {
        val merged = TextRegionSegmentationPolicy.mergeNearbyLines(
            listOf(
                TextRegionSegmentationPolicy.Region("Hello", bounds(10, 10, 90, 30), 0.9f),
                TextRegionSegmentationPolicy.Region("there", bounds(12, 32, 88, 52), 0.8f),
                TextRegionSegmentationPolicy.Region("Other", bounds(150, 150, 230, 170), 0.9f)
            )
        )

        assertEquals(2, merged.size)
        assertEquals("Hello there", merged.first().text)
        assertEquals(bounds(10, 10, 90, 52), merged.first().bounds)
        assertEquals(0.85f, merged.first().confidence, 0.001f)
    }

    @Test fun mergesVerticalColumnsInRightToLeftColumnOrder() {
        val merged = TextRegionSegmentationPolicy.mergeNearbyLines(
            listOf(
                TextRegionSegmentationPolicy.Region(
                    "左", bounds(50, 0, 70, 60), 0.8f, TextWritingMode.VERTICAL
                ),
                TextRegionSegmentationPolicy.Region(
                    "下", bounds(80, 32, 100, 60), 0.9f, TextWritingMode.VERTICAL
                ),
                TextRegionSegmentationPolicy.Region(
                    "上", bounds(80, 0, 100, 30), 0.9f, TextWritingMode.VERTICAL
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
                    "縦", bounds(10, 0, 30, 80), 0.9f, TextWritingMode.VERTICAL
                ),
                TextRegionSegmentationPolicy.Region(
                    "horizontal", bounds(32, 0, 100, 20), 0.9f, TextWritingMode.HORIZONTAL
                )
            )
        )

        assertEquals(2, merged.size)
    }

    @Test fun longChainsRemainBoundedToSeedRegionScale() {
        val lines = (0..12).map { index ->
            TextRegionSegmentationPolicy.Region(
                "line$index",
                bounds(0, index * 22, 80, index * 22 + 20),
                0.8f
            )
        }

        val merged = TextRegionSegmentationPolicy.mergeNearbyLines(lines)
        assertTrue(merged.size > 1)
        assertEquals(lines.size, merged.sumOf { it.text.split(" ").size })
    }
}
