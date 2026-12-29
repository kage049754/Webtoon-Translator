package com.claude.webtoontranslator.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class BoundedCacheTest {
    @Test fun evictsLeastRecentlyUsedEntry() {
        val cache = BoundedCache<String, String>(2)
        cache["a"] = "first"
        cache["b"] = "second"
        assertEquals("first", cache["a"])
        cache["c"] = "third"
        assertNull(cache["b"])
        assertEquals("first", cache["a"])
    }

    @Test fun preservesCaseAndClears() {
        val cache = BoundedCache<String, String>(2)
        cache["US"] = "upper"
        cache["us"] = "lower"
        assertEquals("upper", cache["US"])
        assertEquals("lower", cache["us"])
        cache.clear()
        assertNull(cache["US"])
    }
}
