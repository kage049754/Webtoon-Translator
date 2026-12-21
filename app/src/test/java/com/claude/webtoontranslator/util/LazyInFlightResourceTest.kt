package com.claude.webtoontranslator.util

import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.yield
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.atomic.AtomicInteger

class LazyInFlightResourceTest {
    @Test
    fun resourceIsNotCreatedUntilFirstLease() {
        val creations = AtomicInteger(0)
        val resource = LazyInFlightResource(
            createResource = { creations.incrementAndGet() },
            closeResource = {}
        )

        assertEquals(0, creations.get())
        resource.close()
        assertEquals(0, creations.get())
    }

    @Test
    fun concurrentLeasesShareOneCreatedResource() = runBlocking {
        val creations = AtomicInteger(0)
        val resource = LazyInFlightResource(
            createResource = { Any().also { creations.incrementAndGet() } },
            closeResource = {}
        )

        coroutineScope {
            (1..20).map {
                async {
                    resource.withLease { lease ->
                        yield()
                        assertNotNull(lease)
                    }
                }
            }.awaitAll()
        }

        assertEquals(1, creations.get())
        resource.close()
    }

    @Test
    fun closeWaitsForActiveLeaseBeforeClosingResource() = runBlocking {
        var closed = false
        val resource = LazyInFlightResource(
            createResource = { Any() },
            closeResource = { closed = true }
        )

        resource.withLease {
            assertFalse(closed)
            resource.close()
            assertFalse(closed)
        }

        assertTrue(closed)
    }

    @Test(expected = IllegalStateException::class)
    fun closedResourceCannotBeUsedOrRecreated() = runBlocking {
        val creations = AtomicInteger(0)
        val resource = LazyInFlightResource(
            createResource = { Any().also { creations.incrementAndGet() } },
            closeResource = {}
        )

        resource.close()
        resource.withLease { Unit }
    }
}
