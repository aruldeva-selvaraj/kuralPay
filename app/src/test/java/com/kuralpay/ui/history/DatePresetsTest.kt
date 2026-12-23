package com.kuralpay.ui.history

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone

class DatePresetsTest {

    private val ist = TimeZone.getTimeZone("Asia/Kolkata")

    private fun at(year: Int, month: Int, day: Int, hour: Int = 0, minute: Int = 0): Long =
        Calendar.getInstance(ist).apply {
            clear()
            set(year, month - 1, day, hour, minute, 0)
        }.timeInMillis

    // 24 Dec 2026, 3:30 pm IST
    private val now = at(2026, 12, 24, 15, 30)
    private val endOfToday = at(2026, 12, 25) - 1

    @Test
    fun today() {
        assertEquals(DateRange(at(2026, 12, 24), endOfToday, DatePreset.TODAY), DatePresets.range(DatePreset.TODAY, now, ist))
    }

    @Test
    fun yesterday() {
        assertEquals(
            DateRange(at(2026, 12, 23), at(2026, 12, 24) - 1, DatePreset.YESTERDAY),
            DatePresets.range(DatePreset.YESTERDAY, now, ist),
        )
    }

    @Test
    fun `last 7 days includes today`() {
        assertEquals(
            DateRange(at(2026, 12, 18), endOfToday, DatePreset.LAST_7_DAYS),
            DatePresets.range(DatePreset.LAST_7_DAYS, now, ist),
        )
    }

    @Test
    fun `this month starts on the 1st`() {
        assertEquals(
            DateRange(at(2026, 12, 1), endOfToday, DatePreset.THIS_MONTH),
            DatePresets.range(DatePreset.THIS_MONTH, now, ist),
        )
    }

    @Test
    fun `custom comes from the calendar`() {
        assertNull(DatePresets.range(DatePreset.CUSTOM, now, ist))
    }
}
