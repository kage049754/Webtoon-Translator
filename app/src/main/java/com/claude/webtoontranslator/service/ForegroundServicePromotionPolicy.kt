package com.claude.webtoontranslator.service

/**
 * Converts a platform foreground-service promotion failure into a controlled
 * startup failure. The service must stop the start request if Android rejects
 * startForeground(), rather than continuing without foreground protection.
 */
internal object ForegroundServicePromotionPolicy {
    fun promote(
        promoteForeground: () -> Unit,
        onFailure: (Exception) -> Unit
    ): Boolean {
        return try {
            promoteForeground()
            true
        } catch (failure: Exception) {
            // Cleanup/reporting must not rethrow the platform's original failure.
            runCatching { onFailure(failure) }
            false
        }
    }
}
