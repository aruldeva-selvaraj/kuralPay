package com.kuralpay.core.listener

import com.kuralpay.core.announcer.AnnounceDecision
import com.kuralpay.core.announcer.Announcer
import com.kuralpay.core.parser.ParseResult
import com.kuralpay.core.parser.TestRules
import com.kuralpay.data.db.RawSampleDao
import com.kuralpay.data.db.RawSampleEntity
import com.kuralpay.data.prefs.ListenerHealthStore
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
import org.junit.Assert.assertTrue
import org.junit.Test
import java.math.BigDecimal

class NotificationProcessorTest {

    private val dao = mockk<RawSampleDao>()
    private val healthStore = mockk<ListenerHealthStore>()
    private val settingsRepository = mockk<SettingsRepository>()
    private val paymentRepository = mockk<PaymentRepository>()
    private val announcer = mockk<Announcer>()

    private fun processor(settings: Settings): NotificationProcessor {
        every { settingsRepository.settings } returns flowOf(settings)
        coEvery { dao.insertAndTrim(any(), any()) } just Runs
        coEvery { healthStore.markEvent(any()) } just Runs
        coEvery { paymentRepository.record(any()) } answers { RecordResult.New(firstArg<Payment>().copy(id = 1)) }
        coEvery { announcer.announce(any()) } returns AnnounceDecision.ANNOUNCE
        return NotificationProcessor(
            settingsRepository, dao, healthStore, TestRules.parser, paymentRepository, announcer, testConfig,
        )
    }

    @Test
    fun `new payment is announced`() = runTest {
        val p = processor(Settings())
        p.process(snapshot(text = "Ramesh paid you ₹75"))
        coVerify(exactly = 1) { announcer.announce(match { it.senderName == "Ramesh" && it.id == 1L }) }
    }

    @Test
    fun `duplicate payment is not announced again`() = runTest {
        val p = processor(Settings())
        coEvery { paymentRepository.record(any()) } answers { RecordResult.Duplicate(firstArg<Payment>().copy(id = 4)) }
        p.process(snapshot(text = "Ramesh paid you ₹75"))
        coVerify(exactly = 0) { announcer.announce(any()) }
    }

    @Test
    fun `credit is saved with app, source and post time`() = runTest {
        val p = processor(Settings())
        val saved = slot<Payment>()
        coEvery { paymentRepository.record(capture(saved)) } answers { RecordResult.New(saved.captured.copy(id = 9)) }

        val result = p.process(snapshot(text = "Ramesh paid you ₹75", postTime = 777L)) as ProcessResult.Parsed

        assertTrue(result.record is RecordResult.New)
        assertEquals(SourceApp.PHONEPE, saved.captured.sourceApp)
        assertEquals(SourceType.NOTIFICATION, saved.captured.sourceType)
        assertEquals(777L, saved.captured.timestamp)
        assertEquals("Ramesh", saved.captured.senderName)
    }

    @Test
    fun `rejected notifications are not saved`() = runTest {
        val p = processor(Settings())
        p.process(snapshot(text = "You won ₹25 cashback"))
        coVerify(exactly = 0) { paymentRepository.record(any()) }
    }

    @Test
    fun `incoming payment is parsed and recorded when recording is on`() = runTest {
        val p = processor(Settings(logOnlyMode = true))
        val saved = slot<RawSampleEntity>()
        coEvery { dao.insertAndTrim(capture(saved), any()) } just Runs

        val result = p.process(
            snapshot(title = "Money received", text = "Received ₹250 from SURESH S", postTime = 42L),
            now = 100L,
        )

        assertTrue(result is ProcessResult.Parsed)
        val parse = (result as ProcessResult.Parsed).result
        assertTrue("expected credit, got $parse", parse is ParseResult.Credit)
        val payment = (parse as ParseResult.Credit).payment
        assertEquals(0, BigDecimal("250").compareTo(payment.amount))
        assertEquals("Suresh S", payment.senderName)

        assertEquals("Money received\nReceived ₹250 from SURESH S", saved.captured.text)
        assertEquals(42L, saved.captured.postedAt)
        coVerify { healthStore.markEvent(100L) }
    }

    @Test
    fun `outgoing payment is parsed as rejected`() = runTest {
        val p = processor(Settings())
        val result = p.process(snapshot(text = "You paid ₹500 to Ramesh Kumar"))
        assertTrue((result as ProcessResult.Parsed).result is ParseResult.Rejected)
    }

    @Test
    fun `does not record when recording is off`() = runTest {
        val p = processor(Settings(logOnlyMode = false))
        assertTrue(p.process(snapshot(text = "Received ₹1 from Arun")) is ProcessResult.Parsed)
        coVerify(exactly = 0) { dao.insertAndTrim(any(), any()) }
    }

    @Test
    fun `non-allowlisted app is filtered and nothing is written`() = runTest {
        val p = processor(Settings(logOnlyMode = true))
        assertEquals(ProcessResult.Filtered, p.process(snapshot(packageName = "com.example.game", text = "Hi")))
        coVerify(exactly = 0) { dao.insertAndTrim(any(), any()) }
        coVerify(exactly = 0) { healthStore.markEvent(any()) }
    }

    @Test
    fun `app disabled in settings allowlist is filtered`() = runTest {
        val p = processor(Settings(allowedPackages = setOf("net.one97.paytm")))
        assertEquals(ProcessResult.Filtered, p.process(snapshot(packageName = "com.phonepe.app", text = "x")))
    }

    @Test
    fun `empty text and repeats are skipped`() = runTest {
        val p = processor(Settings(logOnlyMode = true))
        assertEquals(ProcessResult.Empty, p.process(snapshot(text = "   ")))

        val s = snapshot(text = "Received ₹1 from Arun")
        assertTrue(p.process(s) is ProcessResult.Parsed)
        assertEquals(ProcessResult.Repeat, p.process(s))
        coVerify(exactly = 1) { dao.insertAndTrim(any(), any()) }
    }
}
