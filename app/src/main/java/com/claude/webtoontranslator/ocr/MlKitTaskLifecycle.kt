package com.claude.webtoontranslator.ocr

import com.google.android.gms.tasks.Task
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.isActive
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

/**
 * Unlike a coroutine, a Google Play services Task usually cannot be cancelled
 * by cancelling await(). Drain it before releasing resources the task may use.
 */
internal suspend fun <T> Task<T>.awaitToCompletionOnCancellation(): T {
    val result = try {
        await()
    } catch (cancelled: CancellationException) {
        if (currentCoroutineContext().isActive) throw cancelled

        // Keep the input bitmap and ML Kit client alive until the native task
        // has completed. This wait is cleanup, not a way to publish its result.
        withContext(NonCancellable) {
            runCatching { await() }
        }
        throw cancelled
    }

    currentCoroutineContext().ensureActive()
    return result
}
