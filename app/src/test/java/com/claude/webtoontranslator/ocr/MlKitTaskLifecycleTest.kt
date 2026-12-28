package com.claude.webtoontranslator.ocr

import com.google.android.gms.tasks.TaskCompletionSource
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MlKitTaskLifecycleTest {
    @Test
    fun generatedNativeTaskCompletionAndCoroutineCancellationInterleavingsPreserveOwnership() = runBlocking {
        val executor = Executors.newFixedThreadPool(2)
        try {
            repeat(120) { round ->
                val source = TaskCompletionSource<String>()
                val expected = "native-result-$round"
                val pending = async(Dispatchers.Unconfined, start = CoroutineStart.UNDISPATCHED) {
                    source.task.awaitToCompletionOnCancellation()
                }

                when (round % 3) {
                    0 -> {
                        // Native completion wins; a later coroutine cancel cannot erase the result.
                        source.setResult(expected)
                        assertEquals(expected, pending.await())
                        pending.cancel()
                    }
                    1 -> {
                        // Coroutine cancellation wins; it must wait for the native task to drain.
                        pending.cancel()
                        assertFalse("round=$round cleanup must await the native task", pending.isCompleted)
                        source.setResult(expected)
                    }
                    else -> {
                        // Race both terminal events behind the same barrier. Either outcome is
                        // valid, but the underlying task must still complete and must not be cancelled.
                        val ready = CountDownLatch(2)
                        val release = CountDownLatch(1)
                        val completion = executor.submit {
                            ready.countDown()
                            check(release.await(2, TimeUnit.SECONDS))
                            source.setResult(expected)
                        }
                        val cancellation = executor.submit {
                            ready.countDown()
                            check(release.await(2, TimeUnit.SECONDS))
                            pending.cancel()
                        }
                        assertTrue("round=$round race workers ready", ready.await(2, TimeUnit.SECONDS))
                        release.countDown()
                        completion.get(2, TimeUnit.SECONDS)
                        cancellation.get(2, TimeUnit.SECONDS)
                    }
                }

                pending.join()
                assertTrue("round=$round native Task completed", source.task.isComplete)
                assertFalse("round=$round coroutine cancellation must not cancel ML Kit Task", source.task.isCanceled)

                if (round % 3 == 0) {
                    assertFalse("round=$round completed result must remain successful", pending.isCancelled)
                    assertEquals(expected, pending.await())
                } else if (round % 3 == 1) {
                    assertTrue("round=$round cancellation must remain observable", pending.isCancelled)
                } else if (!pending.isCancelled) {
                    assertEquals(expected, pending.await())
                }
            }
        } finally {
            executor.shutdownNow()
            assertTrue("race executor shuts down", executor.awaitTermination(2, TimeUnit.SECONDS))
        }
    }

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
