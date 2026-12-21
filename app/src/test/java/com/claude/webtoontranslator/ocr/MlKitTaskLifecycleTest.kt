package com.claude.webtoontranslator.ocr

import com.google.android.gms.tasks.TaskCompletionSource
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MlKitTaskLifecycleTest {
    @Test
    fun cancellationWaitsForUnderlyingTaskBeforeReturning() = runBlocking {
        val source = TaskCompletionSource<String>()
        val enteredAwait = CompletableDeferred<Unit>()

        val pending = async(Dispatchers.Default) {
            enteredAwait.complete(Unit)
            source.task.awaitToCompletionOnCancellation()
        }

        enteredAwait.await()
        pending.cancel()
        delay(30)

        // await() is cancellable, but the underlying Play services task is not.
        // The helper must keep cleanup pending until that task has completed.
        assertFalse(pending.isCompleted)
        assertFalse(source.task.isCanceled)

        source.setResult("finished")
        try {
            pending.await()
            throw AssertionError("Expected cancellation to be propagated")
        } catch (_: CancellationException) {
            // Expected after the underlying task has safely completed.
        }

        assertTrue(pending.isCancelled)
        assertTrue(source.task.isComplete)
    }
}
