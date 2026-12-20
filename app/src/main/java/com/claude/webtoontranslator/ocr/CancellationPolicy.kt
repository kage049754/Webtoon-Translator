package com.claude.webtoontranslator.ocr

import kotlinx.coroutines.CancellationException

/**
 * Convert ordinary model-query failures to a safe fallback without swallowing
 * coroutine cancellation. Cancellation must remain observable by the caller.
 */
internal suspend fun <T> preserveCancellationOrDefault(
    defaultValue: T,
    action: suspend () -> T
): T = try {
    action()
} catch (cancelled: CancellationException) {
    throw cancelled
} catch (_: Exception) {
    defaultValue
}
