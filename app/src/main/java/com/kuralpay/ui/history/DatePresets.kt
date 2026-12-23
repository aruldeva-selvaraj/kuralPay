package com.kuralpay.ui.history

import com.kuralpay.core.time.DayBoundaries
import java.util.TimeZone

/** Quick date chips in History; [CUSTOM] is a range picked in the calendar. */
enum class DatePreset { TODAY, YESTERDAY, LAST_7_DAYS, THIS_MONTH, CUSTOM }

/** Inclusive local-time range, and which chip produced it. */
data class DateRange(val from: Long, val to: Long, val preset: DatePreset = DatePreset.CUSTOM)

/** Ranges for the quick chips. Pure, unit-tested. */
object DatePresets {

    /** @return the range for [preset] as of [now]; null for [DatePreset.CUSTOM] (picked in the calendar). */
    fun range(preset: DatePreset, now: Long, timeZone: TimeZone = TimeZone.getDefault()): DateRange? {
        val todayStart = DayBoundaries.startOfDay(now, timeZone)
        val endOfToday = DayBoundaries.startOfNextDay(now, timeZone) - 1
        val from = when (preset) {
            DatePreset.TODAY -> todayStart
            DatePreset.YESTERDAY -> DayBoundaries.lastDays(todayStart, 2, timeZone).first()
            DatePreset.LAST_7_DAYS -> DayBoundaries.lastDays(todayStart, 7, timeZone).first()
            DatePreset.THIS_MONTH -> DayBoundaries.startOfMonth(now, timeZone)
            DatePreset.CUSTOM -> return null
        }
        val to = if (preset == DatePreset.YESTERDAY) todayStart - 1 else endOfToday
        return DateRange(from, to, preset)
    }
}
