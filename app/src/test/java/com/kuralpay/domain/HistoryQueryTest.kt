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
    fun `all field searches every text field and the amount text`() {
        val q = HistoryQuery.of(HistoryFilter(search = "500"))
        assertTrue(q.inName && q.inVpa && q.inUtr && q.inAmountText)
        assertEquals(0L, q.minPaise)
        assertEquals(Long.MAX_VALUE, q.maxPaise)
    }

    @Test
    fun `name, upi and reference fields search only themselves`() {
        val name = HistoryQuery.of(HistoryFilter(search = "ram", field = SearchField.NAME))
        assertTrue(name.inName)
        assertFalse(name.inVpa || name.inUtr || name.inAmountText)

        val upi = HistoryQuery.of(HistoryFilter(search = "@okaxis", field = SearchField.UPI_ID))
        assertEquals("%@okaxis%", upi.search)
        assertTrue(upi.inVpa)
        assertFalse(upi.inName || upi.inUtr || upi.inAmountText)

        val ref = HistoryQuery.of(HistoryFilter(search = "4123", field = SearchField.REFERENCE))
        assertTrue(ref.inUtr)
        assertFalse(ref.inName || ref.inVpa || ref.inAmountText)
    }

    @Test
    fun `amount field becomes a paise range, not text search`() {
        val q = HistoryQuery.of(HistoryFilter(search = "500", field = SearchField.AMOUNT))
        assertNull(q.search)
        assertEquals(50_000L, q.minPaise)
        assertEquals(50_099L, q.maxPaise)
    }

    @Test
    fun `invalid amount matches nothing, empty amount matches everything`() {
        val bad = HistoryQuery.of(HistoryFilter(search = "abc", field = SearchField.AMOUNT))
        assertTrue(bad.minPaise > bad.maxPaise)
        val empty = HistoryQuery.of(HistoryFilter(search = " ", field = SearchField.AMOUNT))
        assertEquals(0L, empty.minPaise)
        assertEquals(Long.MAX_VALUE, empty.maxPaise)
    }

    @Test
    fun `date range passes through`() {
        val q = HistoryQuery.of(HistoryFilter(from = 100, to = 200))
        assertEquals(100L, q.from)
        assertEquals(200L, q.to)
    }
}
