package com.claude.webtoontranslator.studio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class EphemeralBatchProgressPolicyTest {
    @Test
    fun emptyArchiveHasNoProgressSnapshot() {
        assertNull(EphemeralBatchProgressPolicy.create(0, 0))
        assertNull(EphemeralBatchProgressPolicy.create(1, -1))
    }

    @Test
    fun progressIsClampedToValidPageBounds() {
        val before = EphemeralBatchProgressPolicy.create(-3, 5)!!
        val after = EphemeralBatchProgressPolicy.create(8, 5)!!

        assertEquals(0, before.completedPages)
        assertEquals(5, after.completedPages)
        assertEquals(1f, after.fraction, 0f)
    }

    @Test
    fun progressReportsOnlyCompletedPages() {
        val partial = EphemeralBatchProgressPolicy.create(2, 5)!!
        val complete = EphemeralBatchProgressPolicy.create(5, 5)!!

        assertEquals(0.4f, partial.fraction, 0.0001f)
        assertFalse(partial.isComplete)
        assertTrue(complete.isComplete)
    }
}
