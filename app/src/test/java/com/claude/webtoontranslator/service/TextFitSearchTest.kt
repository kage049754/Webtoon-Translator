package com.claude.webtoontranslator.service

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TextFitSearchTest {
    @Test fun returnsMaximumWhenItFits() {
        assertEquals(20f, TextFitSearch.find(4f, 20f) { it <= 20f }!!, 0.001f)
    }

    @Test fun findsTheLargestFittingSize() {
        val size = TextFitSearch.find(4f, 20f) { it <= 13f }!!
        assertTrue(size <= 13f && size >= 12.98f)
    }

    @Test fun reportsWhenMinimumDoesNotFit() {
        assertNull(TextFitSearch.find(4f, 20f) { false })
    }
}
