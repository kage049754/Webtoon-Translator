package com.claude.webtoontranslator.ocr

import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit

/**
 * Bounds concurrent ML Kit recognizer requests to reduce native bitmap/model
 * pressure while preserving structured concurrency and cancellation semantics.
 */
internal class OcrRecognizerConcurrencyGate(maxConcurrent: Int = 2) {
    private val semaphore = Semaphore(maxConcurrent.also { require(it > 0) })

    suspend fun <T> withPermit(action: suspend () -> T): T =
        semaphore.withPermit { action() }
}
