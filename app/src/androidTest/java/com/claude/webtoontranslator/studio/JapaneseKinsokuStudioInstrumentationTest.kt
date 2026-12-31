package com.claude.webtoontranslator.studio

import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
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
        composeRule.setContent {
            Text(
                text = source,
                modifier = Modifier.width(56.dp),
                style = TextStyle(
                    fontSize = 16.sp,
                    localeList = LocaleList("ja-JP"),
                    lineBreak = LineBreak(
                        strategy = LineBreak.Strategy.HighQuality,
                        strictness = LineBreak.Strictness.Strict,
                        wordBreak = LineBreak.WordBreak.Phrase
                    )
                ),
                onTextLayout = { layoutResult = it }
            )
        }
        composeRule.waitForIdle()

        val layout = requireNotNull(layoutResult)
        assertTrue("Fixture should wrap to several lines", layout.lineCount > 1)
        for (lineIndex in 0 until layout.lineCount) {
            val start = layout.getLineStart(lineIndex)
            val end = layout.getLineEnd(lineIndex, visibleEnd = true)
            val line = source.substring(start, end).trim()
            if (line.isNotBlank()) {
                assertFalse("A line cannot start with a kinsoku-prohibited character: $line",
                    KinsokuLineBreakPolicy.hasLineStartViolation(line))
                assertFalse("A line cannot end with an opening bracket: $line",
                    KinsokuLineBreakPolicy.hasLineEndViolation(line))
            }
        }
    }
}
