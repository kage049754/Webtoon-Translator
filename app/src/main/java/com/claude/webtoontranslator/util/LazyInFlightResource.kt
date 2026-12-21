package com.claude.webtoontranslator.util

/**
 * Lazily creates a native/SDK resource on first use and defers close until
 * every in-flight operation releases its lease.
 *
 * Creation, lease acquisition, and retirement share one lock. This prevents
 * a caller from acquiring a client after close() has retired it.
 */
internal class LazyInFlightResource<T : Any>(
    private val createResource: () -> T,
    closeResource: (T) -> Unit
) {
    private val lock = Any()
    private val retainer = InFlightResourceRetainer(closeResource = closeResource)
    private var resource: T? = null
    private var closed = false

    suspend fun <R> withLease(operation: suspend (T) -> R): R {
        val activeResource = synchronized(lock) {
            check(!closed) { "Resource is closed" }
            val current = resource ?: createResource().also { resource = it }
            retainer.acquire(current)
            current
        }

        return try {
            operation(activeResource)
        } finally {
            retainer.release(activeResource)
        }
    }

    fun close() {
        synchronized(lock) {
            if (closed) return
            closed = true
            resource?.let(retainer::retire)
            resource = null
        }
    }
}
