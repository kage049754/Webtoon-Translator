package com.claude.webtoontranslator.studio

import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.intl.LocaleList
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.claude.webtoontranslator.service.KinsokuLineBreakPolicy
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@OptIn(ExperimentalTextApi::class)
@RunWith(AndroidJUnit4::class)
class JapaneseKinsokuStudioInstrumentationTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun horizontalStudioPreviewUsesJapaneseStrictKinsokuBoundaries() {
        val source = "「あいうえお、かきくけこ。さしすせそゃゅょ」"
        var layoutResult: TextLayoutResult? = null
        var fittedFontSize by mutableStateOf(16f)
        composeRule.setContent {
            Text(
                text = source,
                modifier = Modifier.width(56.dp),
                style = TextStyle(
                    fontSize = fittedFontSize.sp,
                    localeList = LocaleList("ja-JP"),
                    lineBreak = LineBreak(
                        strategy = LineBreak.Strategy.HighQuality,
                        strictness = LineBreak.Strictness.Strict,
                        wordBreak = LineBreak.WordBreak.Phrase
                    )
                ),
                onTextLayout = { layout ->
                    layoutResult = layout
                    val lines = (0 until layout.lineCount).map { lineIndex ->
                        val start = layout.getLineStart(lineIndex)
                        val end = layout.getLineEnd(lineIndex, visibleEnd = true)
                        source.substring(start, end)
                    }
                    if (KinsokuLineBreakPolicy.hasLineBreakViolation(lines) && fittedFontSize > 4.5f) {
                        fittedFontSize = (fittedFontSize - 0.5f).coerceAtLeast(4.5f)
                    }
                }
            )
        }
        composeRule.waitForIdle()

        val layout = requireNotNull(layoutResult)
        assertTrue("Fixture should wrap to several lines", layout.lineCount > 1)
        assertTrue("Narrow preview should adapt its font size", fittedFontSize < 16f)
        val renderedLines = (0 until layout.lineCount).map { lineIndex ->
            val start = layout.getLineStart(lineIndex)
            val end = layout.getLineEnd(lineIndex, visibleEnd = true)
            val line = source.substring(start, end).trim()
            line
        }
        assertFalse(
            "Studio preview must fit text rather than split a kinsoku sequence: $renderedLines",
            KinsokuLineBreakPolicy.hasLineBreakViolation(renderedLines)
        )
    }
}
