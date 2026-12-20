package com.claude.webtoontranslator.ocr

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test

class CancellationPolicyTest {
    @Test fun returnsActionResultWhenSuccessful() = runBlocking {
        assertEquals("ready", preserveCancellationOrDefault("fallback") { "ready" })
    }

    @Test fun usesFallbackForOrdinaryFailures() = runBlocking {
        assertEquals(
            false,
            preserveCancellationOrDefault(defaultValue = false) {
                throw IllegalStateException("model inventory unavailable")
            }
        )
    }

    @Test fun propagatesCoroutineCancellation() = runBlocking {
        var propagated = false
        try {
            preserveCancellationOrDefault(defaultValue = false) {
                throw CancellationException("caller stopped")
            }
        } catch (_: CancellationException) {
            propagated = true
        }
        assertEquals(true, propagated)
    }
}
