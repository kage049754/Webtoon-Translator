package com.claude.webtoontranslator.service

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OverlayColorPolicyTest {
    @Test
    fun lightBubbleUsesDarkReadableText() {
        assertTrue(OverlayColorPolicy.isLight(0xFFFFFFFF.toInt()))
        assertEquals(0xFF000000.toInt(), OverlayColorPolicy.readableForegroundColor(0xFFFFFFFF.toInt()))
        assertEquals(0xFF000000.toInt(), OverlayColorPolicy.readableForegroundColor(0xFFEEEEEE.toInt()))
    }

    @Test
    fun darkBubbleUsesLightReadableText() {
        assertFalse(OverlayColorPolicy.isLight(0xFF202020.toInt()))
        assertEquals(0xFFFFFFFF.toInt(), OverlayColorPolicy.readableForegroundColor(0xFF202020.toInt()))
        assertEquals(0xFFFFFFFF.toInt(), OverlayColorPolicy.readableForegroundColor(0xFF666666.toInt()))
    }
}
