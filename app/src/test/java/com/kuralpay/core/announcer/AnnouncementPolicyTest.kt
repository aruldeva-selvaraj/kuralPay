package com.kuralpay.core.announcer

import com.kuralpay.domain.Payment
import com.kuralpay.domain.Settings
import com.kuralpay.domain.SourceApp
import com.kuralpay.domain.SourceType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.math.BigDecimal
import java.util.Calendar
import java.util.TimeZone

class AnnouncementPolicyTest {

    private fun payment(amount: String) = Payment(
        amount = BigDecimal(amount),
        senderName = "Ramesh",
        senderVpa = null,
        utr = null,
        sourceApp = SourceApp.GPAY,
        sourceType = SourceType.NOTIFICATION,
        rawText = "",
        timestamp = 0,
    )

    private val noon = 12 * 60

    @Test
    fun `announces by default`() =
        assertEquals(AnnounceDecision.ANNOUNCE, AnnouncementPolicy.decide(payment("1"), Settings(), noon))

    @Test
    fun `disabled announcements win`() = assertEquals(
        AnnounceDecision.DISABLED,
        AnnouncementPolicy.decide(payment("500"), Settings(announcementsEnabled = false), noon),
    )

    @Test
    fun `below minimum amount is skipped, equal is announced`() {
        val settings = Settings(minimumAmount = 100)
        assertEquals(AnnounceDecision.BELOW_MINIMUM, AnnouncementPolicy.decide(payment("99.99"), settings, noon))
        assertEquals(AnnounceDecision.ANNOUNCE, AnnouncementPolicy.decide(payment("100"), settings, noon))
    }

    @Test
    fun `quiet hours apply only when enabled`() {
        val quiet = Settings(quietHoursEnabled = true, quietStartMinutes = 22 * 60, quietEndMinutes = 7 * 60)
        assertEquals(AnnounceDecision.QUIET_HOURS, AnnouncementPolicy.decide(payment("500"), quiet, 23 * 60))
        assertEquals(
            AnnounceDecision.ANNOUNCE,
            AnnouncementPolicy.decide(payment("500"), quiet.copy(quietHoursEnabled = false), 23 * 60),
        )
    }

    @Test
    fun `overnight window wraps midnight`() {
        val start = 22 * 60
        val end = 7 * 60
        assertTrue(AnnouncementPolicy.isInQuietHours(22 * 60, start, end))
        assertTrue(AnnouncementPolicy.isInQuietHours(0, start, end))
        assertTrue(AnnouncementPolicy.isInQuietHours(6 * 60 + 59, start, end))
        assertFalse(AnnouncementPolicy.isInQuietHours(7 * 60, start, end))
        assertFalse(AnnouncementPolicy.isInQuietHours(21 * 60 + 59, start, end))
    }

    @Test
    fun `same-day window`() {
        assertTrue(AnnouncementPolicy.isInQuietHours(13 * 60, 13 * 60, 14 * 60))
        assertFalse(AnnouncementPolicy.isInQuietHours(14 * 60, 13 * 60, 14 * 60))
        assertFalse(AnnouncementPolicy.isInQuietHours(12 * 60, 13 * 60, 14 * 60))
    }

    @Test
    fun `equal start and end means never quiet`() =
        assertFalse(AnnouncementPolicy.isInQuietHours(5 * 60, 5 * 60, 5 * 60))

    @Test
    fun `minute of day uses the given time zone`() {
        val ist = TimeZone.getTimeZone("Asia/Kolkata")
        val millis = Calendar.getInstance(ist).apply {
            clear()
            set(2026, Calendar.DECEMBER, 23, 21, 45, 0)
        }.timeInMillis
        assertEquals(21 * 60 + 45, AnnouncementPolicy.minuteOfDay(millis, ist))
    }
}
