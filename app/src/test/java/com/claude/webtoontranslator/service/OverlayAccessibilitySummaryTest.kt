package com.claude.webtoontranslator.service

import org.junit.Assert.assertEquals
import org.junit.Test

class OverlayAccessibilitySummaryTest {
    @Test fun emptyOrBlankTranslationsProduceAnEmptyDescription() {
        assertEquals("", OverlayAccessibilitySummary.from(emptyList()))
        assertEquals("", OverlayAccessibilitySummary.from(listOf("", "  ", "\n")))
    }

    @Test fun translationsAreJoinedInTheirOriginalReadingOrder() {
        assertEquals(
            "First bubble. Second bubble. Third bubble",
            OverlayAccessibilitySummary.from(
                listOf("First bubble", "Second bubble", "Third bubble")
            )
        )
    }

    @Test fun surroundingWhitespaceIsTrimmedBeforeJoining() {
        assertEquals(
            "こんにちは. 안녕하세요",
            OverlayAccessibilitySummary.from(listOf(" こんにちは ", " 안녕하세요 "))
        )
    }
}
