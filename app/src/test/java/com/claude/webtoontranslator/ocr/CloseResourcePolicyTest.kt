package com.claude.webtoontranslator.ocr

import org.junit.Assert.assertEquals
import org.junit.Test

class CloseResourcePolicyTest {
    @Test fun attemptsEveryResourceWhenOneCloseThrows() {
        val attempted = mutableListOf<Int>()

        closeEachSafely(listOf(1, 2, 3)) { resource ->
            attempted += resource
            if (resource == 2) error("simulated SDK close failure")
        }

        assertEquals(listOf(1, 2, 3), attempted)
    }

    @Test fun closesAllResourcesWhenNoFailuresOccur() {
        val attempted = mutableListOf<String>()

        closeEachSafely(listOf("ocr", "translation", "language-id")) {
            attempted += it
        }

        assertEquals(listOf("ocr", "translation", "language-id"), attempted)
    }

    @Test fun emptyResourceListIsSafe() {
        closeEachSafely(emptyList<Int>()) { error("must not be called") }
    }
}
