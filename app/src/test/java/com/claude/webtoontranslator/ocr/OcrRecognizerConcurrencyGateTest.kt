package com.claude.webtoontranslator.ocr

import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class OcrRecognizerConcurrencyGateTest {
    @Test fun limitsConcurrentRecognizerWorkToConfiguredBound() = runBlocking {
        val gate = OcrRecognizerConcurrencyGate(maxConcurrent = 2)
        val active = AtomicInteger(0)
        val maximum = AtomicInteger(0)

        coroutineScope {
            (1..8).map {
                async {
                    gate.withPermit {
                        val now = active.incrementAndGet()
                        maximum.updateAndGet { previous -> maxOf(previous, now) }
                        delay(20)
                        active.decrementAndGet()
                    }
                }
            }.awaitAll()
        }

        assertTrue(maximum.get() <= 2)
        assertEquals(0, active.get())
    }

    @Test fun cancellationReleasesTheRecognizerPermit() = runBlocking {
        val gate = OcrRecognizerConcurrencyGate(maxConcurrent = 1)
        val acquired = CompletableDeferred<Unit>()
        val worker = launch {
            gate.withPermit {
                acquired.complete(Unit)
                awaitCancellation()
            }
        }

        acquired.await()
        worker.cancelAndJoin()

        val nextResult = withTimeout(1_000) {
            gate.withPermit { "available" }
        }
        assertEquals("available", nextResult)
    }
}
