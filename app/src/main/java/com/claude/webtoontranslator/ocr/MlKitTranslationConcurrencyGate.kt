package com.claude.webtoontranslator.ocr

import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit

/**
 * Bounds concurrent on-device translation operations. Dense comic pages can
 * produce many independent OCR blocks; limiting native ML Kit work avoids
 * creating pressure proportional to the number of detected text regions.
 */
internal class MlKitTranslationConcurrencyGate(maxConcurrent: Int = 2) {
    private val semaphore = Semaphore(maxConcurrent.also { require(it > 0) })

    suspend fun <T> withPermit(action: suspend () -> T): T =
        semaphore.withPermit { action() }
}
