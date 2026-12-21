package com.claude.webtoontranslator.service

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CaptureDisplayGeometryPolicyTest {
    @Test fun validWindowBoundsProduceCaptureGeometry() {
        assertEquals(
            CaptureDisplayGeometry(2400, 1080, 440),
            CaptureDisplayGeometryPolicy.fromBounds(2400, 1080, 440)
        )
    }

    @Test fun invalidWindowBoundsOrDensityAreRejected() {
        assertEquals(null, CaptureDisplayGeometryPolicy.fromBounds(0, 1080, 440))
        assertEquals(null, CaptureDisplayGeometryPolicy.fromBounds(2400, -1, 440))
        assertEquals(null, CaptureDisplayGeometryPolicy.fromBounds(2400, 1080, 0))
    }

    @Test fun rotationThatSwapsDimensionsRequiresReconfigure() {
        val portrait = CaptureDisplayGeometry(1080, 2400, 440)
        val landscape = CaptureDisplayGeometry(2400, 1080, 440)

        assertTrue(CaptureDisplayGeometryPolicy.requiresReconfigure(portrait, landscape))
    }

    @Test fun densityChangeRequiresReconfigureEvenWhenDimensionsStayTheSame() {
        val before = CaptureDisplayGeometry(1080, 2400, 440)
        val after = CaptureDisplayGeometry(1080, 2400, 480)

        assertTrue(CaptureDisplayGeometryPolicy.requiresReconfigure(before, after))
    }

    @Test fun unchangedGeometryDoesNotReconfigure() {
        val current = CaptureDisplayGeometry(1080, 2400, 440)
        assertFalse(CaptureDisplayGeometryPolicy.requiresReconfigure(current, current))
    }

    @Test fun invalidNextGeometryIsIgnored() {
        val current = CaptureDisplayGeometry(1080, 2400, 440)
        val invalid = CaptureDisplayGeometry(0, 2400, 440)

        assertFalse(CaptureDisplayGeometryPolicy.requiresReconfigure(current, invalid))
    }

    @Test fun cropDimensionsNeverExceedTheAvailableFrame() {
        val geometry = CaptureDisplayGeometry(2400, 1080, 440)

        assertEquals(2000, CaptureDisplayGeometryPolicy.cropWidth(2000, geometry))
        assertEquals(1080, CaptureDisplayGeometryPolicy.cropHeight(1200, geometry))
    }

    @Test fun capturedAppWindowUsesItsReportedDimensionsAndDisplayDensity() {
        val display = CaptureDisplayGeometry(2400, 1080, 440)

        val captured = CaptureDisplayGeometryPolicy.forCapturedContent(
            display,
            1280,
            720
        )

        assertEquals(CaptureDisplayGeometry(1280, 720, 440), captured)
        assertTrue(
            CaptureDisplayGeometryPolicy.requiresReconfigure(
                display,
                captured!!
            )
        )
    }

    @Test fun invalidCapturedWindowDimensionsAreIgnored() {
        val display = CaptureDisplayGeometry(2400, 1080, 440)

        assertEquals(
            null,
            CaptureDisplayGeometryPolicy.forCapturedContent(display, 0, 720)
        )
        assertEquals(
            null,
            CaptureDisplayGeometryPolicy.forCapturedContent(display, 1280, -1)
        )
    }
}
