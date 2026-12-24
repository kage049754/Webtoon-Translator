package com.claude.webtoontranslator.util

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

class InFlightResourceRetainerTest {
    private class Resource {
        val closeCount = AtomicInteger(0)
    }

    @Test fun retirementWaitsForEveryActiveLease() {
        val resource = Resource()
        val retainer = InFlightResourceRetainer<Resource> { it.closeCount.incrementAndGet() }

        retainer.acquire(resource)
        retainer.acquire(resource)
        retainer.retire(resource)

        assertEquals(0, resource.closeCount.get())

        retainer.release(resource)
        assertEquals(0, resource.closeCount.get())

        retainer.release(resource)
        assertEquals(1, resource.closeCount.get())
    }

    @Test fun unusedResourceClosesImmediatelyAndOnlyOnce() {
        val resource = Resource()
        val retainer = InFlightResourceRetainer<Resource> { it.closeCount.incrementAndGet() }

        retainer.retire(resource)
        retainer.retire(resource)

        assertEquals(1, resource.closeCount.get())
    }

    @Test fun differentResourcesHaveIndependentLifetimes() {
        val first = Resource()
        val second = Resource()
        val retainer = InFlightResourceRetainer<Resource> { it.closeCount.incrementAndGet() }

        retainer.acquire(first)
        retainer.retire(first)
        retainer.retire(second)

        assertEquals(0, first.closeCount.get())
        assertEquals(1, second.closeCount.get())

        retainer.release(first)
        assertEquals(1, first.closeCount.get())
    }

    @Test fun retiredResourceCannotBeAcquiredAgain() {
        val resource = Resource()
        val retainer = InFlightResourceRetainer<Resource> { it.closeCount.incrementAndGet() }

        retainer.acquire(resource)
        retainer.retire(resource)

        assertThrows(IllegalStateException::class.java) {
            retainer.acquire(resource)
        }

        retainer.release(resource)
        assertEquals(1, resource.closeCount.get())
    }

    @Test
    fun concurrentRetirementAndFinalReleaseCloseResourceExactlyOnce() {
        val executor = Executors.newFixedThreadPool(2)
        try {
            repeat(100) {
                val resource = Resource()
                val retainer = InFlightResourceRetainer<Resource> {
                    it.closeCount.incrementAndGet()
                }
                val start = CountDownLatch(1)
                retainer.acquire(resource)

                val release = executor.submit {
                    check(start.await(5, TimeUnit.SECONDS))
                    retainer.release(resource)
                }
                val retire = executor.submit {
                    check(start.await(5, TimeUnit.SECONDS))
                    retainer.retire(resource)
                }

                start.countDown()
                release.get(5, TimeUnit.SECONDS)
                retire.get(5, TimeUnit.SECONDS)

                assertEquals("iteration $it", 1, resource.closeCount.get())
            }
        } finally {
            executor.shutdownNow()
        }
    }

    @Test
    fun leaseIsReleasedAndRetiredResourceClosedWhenOperationIsCancelled() = runBlocking {
        val resource = Resource()
        val retainer = InFlightResourceRetainer<Resource> {
            it.closeCount.incrementAndGet()
        }

        val failure = assertThrows(CancellationException::class.java) {
            runBlocking {
                retainer.withLease(resource) {
                    retainer.retire(resource)
                    throw CancellationException("projection ended during capture")
                }
            }
        }

        assertTrue(failure.message!!.contains("projection ended"))
        assertEquals(1, resource.closeCount.get())
    }
}
