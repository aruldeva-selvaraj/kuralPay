package com.kuralpay.core.listener

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RecentContentCacheTest {

    @Test
    fun `same key, when and text is a repeat`() {
        val cache = RecentContentCache()
        val s = snapshot()
        assertFalse(cache.isRepeat(s, "Ramesh paid you ₹10"))
        assertTrue(cache.isRepeat(s, "Ramesh paid you ₹10"))
    }

    @Test
    fun `new when on the same key is a new payment`() {
        val cache = RecentContentCache()
        assertFalse(cache.isRepeat(snapshot(whenTime = 1), "Ramesh paid you ₹10"))
        assertFalse(cache.isRepeat(snapshot(whenTime = 2), "Ramesh paid you ₹10"))
    }

    @Test
    fun `changed text on the same key is processed`() {
        val cache = RecentContentCache()
        assertFalse(cache.isRepeat(snapshot(), "Ramesh paid you ₹10"))
        assertFalse(cache.isRepeat(snapshot(), "Suresh paid you ₹20"))
    }

    @Test
    fun `oldest entries are evicted beyond capacity`() {
        val cache = RecentContentCache(maxEntries = 2)
        cache.isRepeat(snapshot(key = "a"), "x")
        cache.isRepeat(snapshot(key = "b"), "x")
        cache.isRepeat(snapshot(key = "c"), "x")
        assertFalse(cache.isRepeat(snapshot(key = "a"), "x"))
    }
}
