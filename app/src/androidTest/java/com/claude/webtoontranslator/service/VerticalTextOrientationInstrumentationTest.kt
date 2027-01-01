package com.claude.webtoontranslator.service

import android.os.Build
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class VerticalTextOrientationInstrumentationTest {
    @Test
    fun androidIcuKeepsHanUprightAndRotatesLatinRuns() {
        assumeTrue(Build.VERSION.SDK_INT >= 29)

        val runs = VerticalTextOrientationResolver.groupRuns(
            listOf("漢", "A", "B", "C", "字")
        )

        assertEquals(
            listOf(
                VerticalTextRun("漢", VerticalTextOrientation.UPRIGHT),
                VerticalTextRun("ABC", VerticalTextOrientation.ROTATED),
                VerticalTextRun("字", VerticalTextOrientation.UPRIGHT)
            ),
            runs
        )
    }

    @Test
    fun androidIcuKeepsCombiningEnclosingMarkWithItsCluster() {
        assumeTrue(Build.VERSION.SDK_INT >= 29)

        val runs = VerticalTextOrientationResolver.groupRuns(listOf("A\u20DD"))

        assertEquals(
            listOf(VerticalTextRun("A\u20DD", VerticalTextOrientation.UPRIGHT)),
            runs
        )
    }
    @Test
    fun androidIcuAppliesVerticalPresentationFormsToJapanesePunctuation() {
        assumeTrue(Build.VERSION.SDK_INT >= 29)

        val runs = VerticalTextOrientationResolver.groupRuns(
            listOf("、", "。", "「", "」", "『", "』")
        )

        assertEquals(
            listOf(
                VerticalTextRun("、", VerticalTextOrientation.TRANSFORMED_UPRIGHT, "︑"),
                VerticalTextRun("。", VerticalTextOrientation.TRANSFORMED_UPRIGHT, "︒"),
                VerticalTextRun("「", VerticalTextOrientation.TRANSFORMED_ROTATED, "﹁"),
                VerticalTextRun("」", VerticalTextOrientation.TRANSFORMED_ROTATED, "﹂"),
                VerticalTextRun("『", VerticalTextOrientation.TRANSFORMED_ROTATED, "﹃"),
                VerticalTextRun("』", VerticalTextOrientation.TRANSFORMED_ROTATED, "﹄")
            ),
            runs
        )
        assertTrue(runs.none { it.usesRotatedGlyphs })
    }
}
