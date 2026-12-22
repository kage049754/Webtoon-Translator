package com.claude.webtoontranslator.studio

/**
 * Session-only progress for sequential archive translation. It contains no
 * page content and is intentionally not serializable or persisted.
 */
internal data class EphemeralBatchProgress(
    val completedPages: Int,
    val totalPages: Int
) {
    val fraction: Float
        get() = if (totalPages <= 0) 0f else completedPages.toFloat() / totalPages.toFloat()

    val isComplete: Boolean
        get() = totalPages > 0 && completedPages == totalPages
}

internal object EphemeralBatchProgressPolicy {
    fun create(completedPages: Int, totalPages: Int): EphemeralBatchProgress? {
        if (totalPages <= 0) return null
        return EphemeralBatchProgress(
            completedPages = completedPages.coerceIn(0, totalPages),
            totalPages = totalPages
        )
    }
}
