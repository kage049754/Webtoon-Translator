package com.claude.webtoontranslator.studio

import org.junit.Assert.assertEquals
import org.junit.Test

class SessionTerminologyPolicyTest {
    @Test
    fun replacesLiteralTermsIgnoringCase() {
        val result = SessionTerminologyPolicy.apply(
            "The DEMON KING has returned.",
            listOf(SessionTermOverride("demon king", "Demon Lord"))
        )

        assertEquals("The Demon Lord has returned.", result)
    }

    @Test
    fun longerPhrasesTakePrecedenceOverShorterTerms() {
        val result = SessionTerminologyPolicy.apply(
            "The dark knight arrived.",
            listOf(
                SessionTermOverride("knight", "chevalier"),
                SessionTermOverride("dark knight", "shadow knight")
            )
        )

        assertEquals("The shadow knight arrived.", result)
    }

    @Test
    fun preferredWordingIsNotReprocessedByAnotherOverride() {
        val result = SessionTerminologyPolicy.apply(
            "Alpha appeared.",
            listOf(
                SessionTermOverride("Alpha", "Beta"),
                SessionTermOverride("Beta", "Gamma")
            )
        )

        assertEquals("Beta appeared.", result)
    }

    @Test
    fun ignoresBlankOverrideTermsAndValues() {
        val result = SessionTerminologyPolicy.apply(
            "The hero arrived.",
            listOf(
                SessionTermOverride(" ", "champion"),
                SessionTermOverride("hero", " "),
                SessionTermOverride("hero", "protagonist")
            )
        )

        assertEquals("The protagonist arrived.", result)
    }

    @Test
    fun leavesTextUnchangedWhenNoOverrideMatches() {
        val input = "The party entered the dungeon."
        assertEquals(
            input,
            SessionTerminologyPolicy.apply(
                input,
                listOf(SessionTermOverride("dragon", "wyrm"))
            )
        )
    }

    @Test
    fun returnsNullWhenThereIsNoTranslation() {
        assertEquals(
            null,
            SessionTerminologyPolicy.apply(
                null,
                listOf(SessionTermOverride("hero", "champion"))
            )
        )
    }
}
