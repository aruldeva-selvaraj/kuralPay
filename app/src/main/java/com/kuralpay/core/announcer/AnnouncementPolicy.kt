package com.kuralpay.core.announcer

import com.kuralpay.domain.Payment
import com.kuralpay.domain.Settings
import java.math.BigDecimal
import java.util.Calendar
import java.util.TimeZone

/** LOCKED: free trial over and no Pro subscription (the payment is still saved). */
enum class AnnounceDecision { ANNOUNCE, DISABLED, BELOW_MINIMUM, QUIET_HOURS, LOCKED }

/** Whether a payment should be spoken, given the user's settings. Pure logic. */
object AnnouncementPolicy {

    fun decide(payment: Payment, settings: Settings, minuteOfDay: Int): AnnounceDecision = when {
        !settings.announcementsEnabled -> AnnounceDecision.DISABLED
        payment.amount < BigDecimal(settings.minimumAmount) -> AnnounceDecision.BELOW_MINIMUM
        settings.quietHoursEnabled &&
            isInQuietHours(minuteOfDay, settings.quietStartMinutes, settings.quietEndMinutes) ->
            AnnounceDecision.QUIET_HOURS
        else -> AnnounceDecision.ANNOUNCE
    }

    /**
     * [start] inclusive, [end] exclusive, both minutes after midnight.
     * Handles windows that cross midnight (22:00–07:00). start == end means no quiet time.
     */
    fun isInQuietHours(minuteOfDay: Int, start: Int, end: Int): Boolean = when {
        start == end -> false
        start < end -> minuteOfDay in start until end
        else -> minuteOfDay >= start || minuteOfDay < end
    }

    fun minuteOfDay(millis: Long, timeZone: TimeZone = TimeZone.getDefault()): Int =
        Calendar.getInstance(timeZone).run {
            timeInMillis = millis
            get(Calendar.HOUR_OF_DAY) * 60 + get(Calendar.MINUTE)
        }
}
