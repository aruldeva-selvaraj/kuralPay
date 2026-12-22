package com.kuralpay.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HistoryQueryTest {

    @Test
    fun `empty filter matches everything`() {
        val q = HistoryQuery.of(HistoryFilter())
        assertNull(q.search)
        assertTrue(q.allApps)
        assertEquals(0L, q.from)
        assertEquals(Long.MAX_VALUE, q.to)
    }

    @Test
    fun `search becomes a trimmed contains pattern`() {
        assertEquals("%Ramesh%", HistoryQuery.of(HistoryFilter(search = "  Ramesh ")).search)
        assertNull(HistoryQuery.of(HistoryFilter(search = "   ")).search)
    }

    @Test
    fun `like wildcards typed by the user are dropped`() {
        assertEquals("%50%", HistoryQuery.of(HistoryFilter(search = "5%0_")).search)
        assertNull(HistoryQuery.of(HistoryFilter(search = "%")).search)
    }

    @Test
    fun `app filter uses enum names`() {
        val q = HistoryQuery.of(HistoryFilter(apps = setOf(SourceApp.PHONEPE, SourceApp.GPAY)))
        assertFalse(q.allApps)
        assertEquals(listOf("GPAY", "PHONEPE"), q.apps)
    }

    @Test
    fun `date range passes through`() {
        val q = HistoryQuery.of(HistoryFilter(from = 100, to = 200))
        assertEquals(100L, q.from)
        assertEquals(200L, q.to)
    }
}
