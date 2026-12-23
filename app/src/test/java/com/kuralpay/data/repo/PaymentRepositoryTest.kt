package com.kuralpay.data.repo

import android.app.Application
import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.kuralpay.core.dedup.DedupEngine
import com.kuralpay.core.time.TimeSource
import com.kuralpay.data.db.KuralDatabase
import com.kuralpay.domain.HistoryFilter
import com.kuralpay.domain.Payment
import com.kuralpay.domain.SearchField
import com.kuralpay.domain.SourceApp
import com.kuralpay.domain.SourceType
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.math.BigDecimal

/**
 * Repository + real Room (in-memory) on Robolectric.
 * Note: Robolectric downloads an Android runtime jar on first run (needs Maven access).
 */
@RunWith(RobolectricTestRunner::class)
// Plain Application: don't boot the Hilt graph just to test the repository.
@Config(sdk = [34], application = Application::class)
class PaymentRepositoryTest {

    private lateinit var db: KuralDatabase
    private lateinit var repo: PaymentRepository
    private val time = object : TimeSource {
        override fun now() = 5_000_000L
    }

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, KuralDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repo = PaymentRepository(db, DedupEngine(), time)
    }

    @After
    fun tearDown() = db.close()

    private fun payment(
        amount: String = "500",
        name: String? = null,
        vpa: String? = null,
        utr: String? = null,
        app: SourceApp = SourceApp.GPAY,
        at: Long = 1_000_000L,
    ) = Payment(
        amount = BigDecimal(amount),
        senderName = name,
        senderVpa = vpa,
        utr = utr,
        sourceApp = app,
        sourceType = SourceType.NOTIFICATION,
        rawText = "raw",
        timestamp = at,
    )

    @Test
    fun `new payment is saved and counted in the summary`() = runTest {
        val result = repo.record(payment(name = "Ramesh"))
        assertTrue(result is RecordResult.New)
        assertTrue((result as RecordResult.New).payment.id > 0)

        val summary = repo.observeSummarySince(0).first()
        assertEquals(1, summary.count)
        assertEquals(0, BigDecimal("500").compareTo(summary.total))
    }

    @Test
    fun `duplicate from another app is merged, not double counted`() = runTest {
        repo.record(payment(name = "Ramesh", app = SourceApp.GPAY))
        val second = repo.record(payment(vpa = "ramesh@okaxis", utr = "412345678901", app = SourceApp.OTHER, at = 1_030_000))

        assertTrue(second is RecordResult.Duplicate)
        val merged = (second as RecordResult.Duplicate).existing
        assertEquals("Ramesh", merged.senderName)
        assertEquals("ramesh@okaxis", merged.senderVpa)
        assertEquals("412345678901", merged.utr)

        val stored = repo.observePaymentsSince(0).first()
        assertEquals(1, stored.size)
        assertEquals("412345678901", stored.single().utr)
    }

    @Test
    fun `learned vpa name is applied to a later vpa-only payment`() = runTest {
        repo.record(payment(amount = "100", name = "Ramesh", vpa = "ramesh@okaxis", at = 1_000_000))
        val later = repo.record(payment(amount = "250", vpa = "ramesh@okaxis", at = 9_000_000))

        assertTrue(later is RecordResult.New)
        assertEquals("Ramesh", (later as RecordResult.New).payment.senderName)
    }

    @Test
    fun `two same-amount payments from the same app without senders are both kept`() = runTest {
        repo.record(payment(amount = "10", app = SourceApp.PHONEPE, at = 1_000_000))
        val second = repo.record(payment(amount = "10", app = SourceApp.PHONEPE, at = 1_020_000))

        assertTrue(second is RecordResult.New)
        val summary = repo.observeSummarySince(0).first()
        assertEquals(2, summary.count)
        assertEquals(0, BigDecimal("20").compareTo(summary.total))
    }

    @Test
    fun `summary only counts payments since the given time`() = runTest {
        repo.record(payment(amount = "100", name = "Old", at = 1_000))
        repo.record(payment(amount = "200", name = "New", at = 2_000_000))

        val summary = repo.observeSummarySince(1_500_000).first()
        assertEquals(1, summary.count)
        assertEquals(0, BigDecimal("200").compareTo(summary.total))
    }

    @Test
    fun `history filters by search, app and date`() = runTest {
        repo.record(payment(amount = "500", name = "Ramesh Kumar", app = SourceApp.GPAY, at = 1_000_000))
        repo.record(payment(amount = "250", name = "Suresh", app = SourceApp.PHONEPE, at = 2_000_000))
        repo.record(payment(amount = "75", vpa = "priya@oksbi", app = SourceApp.PAYTM, at = 3_000_000))

        assertEquals(3, repo.historyList(HistoryFilter()).size)
        assertEquals("Ramesh Kumar", repo.historyList(HistoryFilter(search = "rames")).single().senderName)
        assertEquals("priya@oksbi", repo.historyList(HistoryFilter(search = "oksbi")).single().senderVpa)
        assertEquals("Suresh", repo.historyList(HistoryFilter(search = "250")).single().senderName)
        assertEquals(
            listOf("Suresh"),
            repo.historyList(HistoryFilter(apps = setOf(SourceApp.PHONEPE))).map { it.senderName },
        )
        assertEquals(
            listOf("Suresh", "Ramesh Kumar"),
            repo.historyList(HistoryFilter(from = 500_000, to = 2_500_000)).map { it.senderName },
        )
    }

    @Test
    fun `history searches only the chosen field`() = runTest {
        repo.record(payment(amount = "500", name = "Ramesh", vpa = "kumar500@okaxis", at = 1_000_000))
        repo.record(payment(amount = "1500", name = "Kumar Stores", vpa = "stores@ybl", at = 2_000_000))
        repo.record(payment(amount = "499.50", name = "Priya", vpa = "priya@oksbi", at = 3_000_000))

        suspend fun names(search: String, field: SearchField) =
            repo.historyList(HistoryFilter(search = search, field = field)).map { it.senderName }.toSet()

        // "kumar": name field finds the shop; UPI ID field finds Ramesh's VPA.
        assertEquals(setOf("Kumar Stores"), names("kumar", SearchField.NAME))
        assertEquals(setOf("Ramesh"), names("kumar", SearchField.UPI_ID))
        assertEquals(setOf("Ramesh", "Kumar Stores"), names("kumar", SearchField.ALL))

        // Amount field: exact rupees, not "contains" (so 500 doesn't find 1500).
        assertEquals(setOf("Ramesh"), names("500", SearchField.AMOUNT))
        assertEquals(setOf("Priya"), names("499.50", SearchField.AMOUNT))
        assertEquals(setOf("Ramesh", "Priya"), names("400-600", SearchField.AMOUNT))
        assertEquals(emptySet<String?>(), names("abc", SearchField.AMOUNT))

        val summary = repo.observeHistorySummary(HistoryFilter(search = "400-1500", field = SearchField.AMOUNT)).first()
        assertEquals(3, summary.count)
        assertEquals(0, BigDecimal("2499.50").compareTo(summary.total))
    }

    @Test
    fun `mark announced persists`() = runTest {
        val id = (repo.record(payment(name = "Ramesh")) as RecordResult.New).payment.id
        repo.markAnnounced(id)
        assertTrue(repo.observePaymentsSince(0).first().single().announced)
    }
}
