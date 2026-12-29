package com.claude.webtoontranslator.util

/** A small in-memory cache with least recently used eviction. */
class BoundedCache<K : Any, V : Any>(private val capacity: Int) {
    init { require(capacity > 0) }

    private val entries = LinkedHashMap<K, V>(capacity, 0.75f, true)

    @Synchronized operator fun get(key: K): V? = entries[key]

    @Synchronized operator fun set(key: K, value: V) {
        entries[key] = value
        if (entries.size > capacity) {
            val oldest = entries.entries.iterator()
            oldest.next()
            oldest.remove()
        }
    }

    @Synchronized fun clear() = entries.clear()
}
