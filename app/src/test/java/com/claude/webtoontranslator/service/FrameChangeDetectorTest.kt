package com.claude.webtoontranslator.service

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class FrameChangeDetectorTest {
    private fun frame(pixels: IntArray = IntArray(100), originX: Int = 0) =
        FrameSignature(1000, 2000, originX, 0, 10, pixels)

    @Test fun firstFrameAndMovedAreaRequireFullScan() {
        val detector = FrameChangeDetector()
        assertEquals(FrameRegion(0, 0, 1000, 2000), detector.changedRegion(frame()))
        detector.remember(frame())
        assertEquals(FrameRegion(0, 0, 1000, 2000), detector.changedRegion(frame(originX = 5)))
    }

    @Test fun detectsLocalChangesAndIgnoresSmallColorDifferences() {
        val detector = FrameChangeDetector()
        val pixels = IntArray(100)
        detector.remember(frame(pixels))
        pixels[44] = 1
        assertNull(detector.changedRegion(frame(pixels)))
        pixels[44] = 0xFFFFFF
        assertEquals(FrameRegion(200, 400, 700, 1400), detector.changedRegion(frame(pixels)))
    }

    @Test fun resetAndLargeChangesRequireFullScan() {
        val detector = FrameChangeDetector()
        detector.remember(frame())
        assertEquals(FrameRegion(0, 0, 1000, 2000), detector.changedRegion(frame(IntArray(100) { 0xFFFFFF })))
        detector.reset()
        assertEquals(FrameRegion(0, 0, 1000, 2000), detector.changedRegion(frame()))
    }
}
