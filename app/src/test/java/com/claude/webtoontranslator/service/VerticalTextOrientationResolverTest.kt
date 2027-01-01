package com.claude.webtoontranslator.service

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class VerticalTextOrientationResolverTest {
    @Test
    fun legacyFallbackClassifiesTransformedJapanesePunctuationBeforeScriptDefaults() {
        assertEquals(
            VerticalTextOrientation.TRANSFORMED_UPRIGHT,
            VerticalTextOrientationResolver.fallbackOrientationForCodePoint(0x3001)
        )
        assertEquals(
            VerticalTextOrientation.TRANSFORMED_UPRIGHT,
            VerticalTextOrientationResolver.fallbackOrientationForCodePoint(0xFF01)
        )
        assertEquals(
            VerticalTextOrientation.TRANSFORMED_ROTATED,
            VerticalTextOrientationResolver.fallbackOrientationForCodePoint(0x300C)
        )
        assertEquals(
            VerticalTextOrientation.TRANSFORMED_ROTATED,
            VerticalTextOrientationResolver.fallbackOrientationForCodePoint(0x30FC)
        )
        assertEquals(
            VerticalTextOrientation.TRANSFORMED_ROTATED,
            VerticalTextOrientationResolver.fallbackOrientationForCodePoint(0x301C)
        )
    }

    @Test
    fun legacyFallbackKeepsCjkScriptsUprightAndLatinSideways() {
        assertEquals(
            VerticalTextOrientation.UPRIGHT,
            VerticalTextOrientationResolver.fallbackOrientationForCodePoint('漢'.code)
        )
        assertEquals(
            VerticalTextOrientation.UPRIGHT,
            VerticalTextOrientationResolver.fallbackOrientationForCodePoint('あ'.code)
        )
        assertEquals(
            VerticalTextOrientation.ROTATED,
            VerticalTextOrientationResolver.fallbackOrientationForCodePoint('A'.code)
        )
        assertEquals(
            VerticalTextOrientation.UPRIGHT,
            VerticalTextOrientationResolver.fallbackOrientationForCodePoint(0x1F600)
        )
    }

    @Test
    fun legacyFallbackUsesVerticalFormsWhenMappedAndRotationWhenUnmapped() {
        val runs = VerticalTextLayoutPolicy.groupRuns(listOf("、", "「", "ー", "A")) {
            VerticalTextOrientationResolver.fallbackOrientationForCodePoint(it)
        }

        assertEquals(listOf("︑", "﹁", "ー", "A"), runs.map { it.renderText })
        assertEquals(listOf("、", "「", "ー", "A"), runs.map { it.text })
        assertEquals(VerticalTextOrientation.TRANSFORMED_UPRIGHT, runs[0].orientation)
        assertEquals(VerticalTextOrientation.TRANSFORMED_ROTATED, runs[1].orientation)
        assertTrue(!runs[0].usesRotatedGlyphs)
        assertTrue(!runs[1].usesRotatedGlyphs)
        assertTrue(runs[2].usesRotatedGlyphs)
        assertTrue(runs[3].usesRotatedGlyphs)
    }
}
