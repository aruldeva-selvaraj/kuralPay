package com.kuralpay.core.sms

import com.kuralpay.core.announcer.AnnounceDecision
import com.kuralpay.core.announcer.Announcer
import com.kuralpay.core.parser.TestRules
import com.kuralpay.data.db.RawSampleDao
import com.kuralpay.data.prefs.SettingsRepository
import com.kuralpay.data.repo.PaymentRepository
import com.kuralpay.data.repo.RecordResult
import com.kuralpay.domain.Payment
import com.kuralpay.domain.Settings
import com.kuralpay.domain.SourceApp
import com.kuralpay.domain.SourceType
import io.mockk.Runs
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.slot
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class SmsProcessorTest {

    private val settings = mockk<SettingsRepository>()
    private val repository = mockk<PaymentRepository>()
    private val announcer = mockk<Announcer>()
    private val rawSampleDao = mockk<RawSampleDao>()

    private val hdfcCredit =
        "Money Received - INR 120.00 in your A/c XX1234 on 23-12-26 from VPA ramesh@okaxis (UPI Ref No 512345678901)"

    private fun processor(s: Settings = Settings(smsBackupEnabled = true)): SmsProcessor {
        every { settings.settings } returns flowOf(s)
        coEvery { repository.record(any()) } answers { RecordResult.New(firstArg<Payment>().copy(id = 1)) }
        coEvery { announcer.announce(any()) } returns AnnounceDecision.ANNOUNCE
        coEvery { rawSampleDao.insertAndTrim(any(), any()) } just Runs
        return SmsProcessor(settings, TestRules.parser, repository, announcer, rawSampleDao)
    }

    @Test
    fun `disabled setting ignores everything`() = runTest {
        val result = processor(Settings(smsBackupEnabled = false)).process("AX-HDFCBK", hdfcCredit, 1L)
        assertEquals(SmsResult.DISABLED, result)
        coVerify(exactly = 0) { repository.record(any()) }
    }

    @Test
    fun `bank credit is saved as BANK_SMS and announced`() = runTest {
        val saved = slot<Payment>()
        val p = processor()
        coEvery { repository.record(capture(saved)) } answers { RecordResult.New(saved.captured.copy(id = 3)) }

        assertEquals(SmsResult.NEW, p.process("AX-HDFCBK", hdfcCredit, 42L, force = true))
        assertEquals(SourceApp.BANK_SMS, saved.captured.sourceApp)
        assertEquals(SourceType.SMS, saved.captured.sourceType)
        assertEquals("ramesh@okaxis", saved.captured.senderVpa)
        assertEquals("512345678901", saved.captured.utr)
        assertEquals(42L, saved.captured.timestamp)
        coVerify(exactly = 1) { announcer.announce(any()) }
    }

    @Test
    fun `personal number is ignored before parsing or storing`() = runTest {
        val p = processor(Settings(smsBackupEnabled = true, logOnlyMode = true))
        assertEquals(SmsResult.NOT_BANK_SENDER, p.process("+919876543210", hdfcCredit, 1L, force = true))
        coVerify(exactly = 0) { rawSampleDao.insertAndTrim(any(), any()) }
        coVerify(exactly = 0) { repository.record(any()) }
    }

    @Test
    fun `bank debit is not a payment`() = runTest {
        val result = processor().process("AX-HDFCBK", "Rs.1,000.00 debited from A/c XX1234 to VPA shop@ybl", 1L, force = true)
        assertEquals(SmsResult.NOT_PAYMENT, result)
    }

    @Test
    fun `duplicate of an announced notification is not announced again`() = runTest {
        val p = processor()
        coEvery { repository.record(any()) } answers { RecordResult.Duplicate(firstArg<Payment>().copy(id = 9)) }
        assertEquals(SmsResult.DUPLICATE, p.process("AX-HDFCBK", hdfcCredit, 1L, force = true))
        coVerify(exactly = 0) { announcer.announce(any()) }
    }

    @Test
    fun `bank sms is recorded as a raw sample when recording is on`() = runTest {
        val p = processor(Settings(smsBackupEnabled = true, logOnlyMode = true))
        p.process("AX-HDFCBK", hdfcCredit, 1L, force = true)
        coVerify(exactly = 1) { rawSampleDao.insertAndTrim(match { it.packageName == "sms" && it.channelId == "AX-HDFCBK" }, any()) }
    }
}
