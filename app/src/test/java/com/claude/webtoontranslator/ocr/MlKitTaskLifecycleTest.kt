package com.claude.webtoontranslator.ocr

import com.google.android.gms.tasks.TaskCompletionSource
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineStart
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

        // UNDISPATCHED runs until the Task.await() suspension point, ensuring
        // the task listener is installed before cancellation is requested.
        val pending = async(start = CoroutineStart.UNDISPATCHED) {
            source.task.awaitToCompletionOnCancellation()
        }

        pending.cancel()
        delay(30)

        // Coroutine cancellation must not be mistaken for native task completion.
        assertFalse(pending.isCompleted)
        assertFalse(source.task.isCanceled)

        source.setResult("finished")
        pending.join()

        assertTrue(pending.isCancelled)
        assertTrue(source.task.isComplete)
    }
}
