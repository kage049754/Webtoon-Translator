package com.claude.webtoontranslator.util

import java.util.Collections
import java.util.IdentityHashMap

/**
 * Defers closing a resource after it is retired until all active users release it.
 *
 * Identity tracking is intentional: two platform resources that compare equal
 * must still have independent lifetimes.
 */
internal class InFlightResourceRetainer<T : Any>(
    private val rememberClosedResources: Boolean = true,
    private val closeResource: (T) -> Unit
) {
    private val lock = Any()
    private val activeLeases = IdentityHashMap<T, Int>()
    private val retired = Collections.newSetFromMap(IdentityHashMap<T, Boolean>())
    private val closed = Collections.newSetFromMap(IdentityHashMap<T, Boolean>())

    fun acquire(resource: T) {
        synchronized(lock) {
            check(resource !in retired && resource !in closed) {
                "Cannot acquire a retired resource"
            }
            activeLeases[resource] = (activeLeases[resource] ?: 0) + 1
        }
    }

    fun retire(resource: T) {
        synchronized(lock) {
            if (resource in retired || resource in closed) return

            if ((activeLeases[resource] ?: 0) > 0) {
                retired.add(resource)
            } else {
                if (rememberClosedResources) closed.add(resource)
                closeResource(resource)
            }
        }
    }

    fun release(resource: T) {
        synchronized(lock) {
            val active = activeLeases[resource]
                ?: error("Cannot release a resource without an active lease")

            if (active > 1) {
                activeLeases[resource] = active - 1
                return
            }

            activeLeases.remove(resource)
            if (retired.remove(resource)) {
                if (rememberClosedResources) closed.add(resource)
                closeResource(resource)
            }
        }
    }
}

/**
 * Keeps a resource alive across a suspend operation, releasing it on every exit path.
 */
internal suspend fun <T : Any, R> InFlightResourceRetainer<T>.withLease(
    resource: T,
    operation: suspend () -> R
): R {
    acquire(resource)
    return try {
        operation()
    } finally {
        release(resource)
    }
}
