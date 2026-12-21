package com.claude.webtoontranslator.service

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class InFlightResourceRetainerTest {
    private class Resource {
        var closeCount: Int = 0
    }

    @Test fun retirementWaitsForEveryActiveLease() {
        val resource = Resource()
        val retainer = InFlightResourceRetainer<Resource> { it.closeCount++ }

        retainer.acquire(resource)
        retainer.acquire(resource)
        retainer.retire(resource)

        assertEquals(0, resource.closeCount)

        retainer.release(resource)
        assertEquals(0, resource.closeCount)

        retainer.release(resource)
        assertEquals(1, resource.closeCount)
    }

    @Test fun unusedResourceClosesImmediatelyAndOnlyOnce() {
        val resource = Resource()
        val retainer = InFlightResourceRetainer<Resource> { it.closeCount++ }

        retainer.retire(resource)
        retainer.retire(resource)

        assertEquals(1, resource.closeCount)
    }

    @Test fun differentResourcesHaveIndependentLifetimes() {
        val first = Resource()
        val second = Resource()
        val retainer = InFlightResourceRetainer<Resource> { it.closeCount++ }

        retainer.acquire(first)
        retainer.retire(first)
        retainer.retire(second)

        assertEquals(0, first.closeCount)
        assertEquals(1, second.closeCount)

        retainer.release(first)
        assertEquals(1, first.closeCount)
    }

    @Test fun retiredResourceCannotBeAcquiredAgain() {
        val resource = Resource()
        val retainer = InFlightResourceRetainer<Resource> { it.closeCount++ }

        retainer.acquire(resource)
        retainer.retire(resource)

        assertThrows(IllegalStateException::class.java) {
            retainer.acquire(resource)
        }

        retainer.release(resource)
        assertEquals(1, resource.closeCount)
    }
}
