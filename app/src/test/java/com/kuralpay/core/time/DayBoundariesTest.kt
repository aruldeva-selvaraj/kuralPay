package com.kuralpay.core.time

import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone

class DayBoundariesTest {

    private val ist: TimeZone = TimeZone.getTimeZone("Asia/Kolkata")

    private fun istMillis(year: Int, month: Int, day: Int, hour: Int, minute: Int): Long =
        Calendar.getInstance(ist).apply {
            clear()
            set(year, month - 1, day, hour, minute, 0)
        }.timeInMillis

    @Test
    fun `start of day is local midnight`() {
        val now = istMillis(2026, 12, 23, 15, 42)
        assertEquals(istMillis(2026, 12, 23, 0, 0), DayBoundaries.startOfDay(now, ist))
    }

    @Test
    fun `just after midnight belongs to the new day`() {
        val now = istMillis(2026, 12, 24, 0, 1)
        assertEquals(istMillis(2026, 12, 24, 0, 0), DayBoundaries.startOfDay(now, ist))
    }

    @Test
    fun `utc date from a date picker maps to the same local date`() {
        val utcMidnight = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            clear()
            set(2026, Calendar.DECEMBER, 23, 0, 0, 0)
        }.timeInMillis
        assertEquals(istMillis(2026, 12, 23, 0, 0), DayBoundaries.localStartOfUtcDate(utcMidnight, ist))
    }

    @Test
    fun `last days are consecutive local midnights ending today`() {
        val today = istMillis(2026, 12, 23, 0, 0)
        val days = DayBoundaries.lastDays(today, 3, ist)
        assertEquals(
            listOf(istMillis(2026, 12, 21, 0, 0), istMillis(2026, 12, 22, 0, 0), today),
            days,
        )
    }

    @Test
    fun `next day start rolls over month and year`() {
        val now = istMillis(2026, 12, 31, 23, 59)
        assertEquals(istMillis(2027, 1, 1, 0, 0), DayBoundaries.startOfNextDay(now, ist))
    }
}
