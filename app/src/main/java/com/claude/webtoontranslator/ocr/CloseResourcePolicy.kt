package com.claude.webtoontranslator.ocr

/**
 * Close every resource even when an individual SDK client throws during cleanup.
 * Ordinary close failures must not prevent later recognizers/translators from closing.
 */
internal inline fun <T> closeEachSafely(
    resources: Iterable<T>,
    close: (T) -> Unit
) {
    resources.forEach { resource ->
        try {
            close(resource)
        } catch (_: Exception) {
            // Continue releasing the remaining resources.
        }
    }
}
