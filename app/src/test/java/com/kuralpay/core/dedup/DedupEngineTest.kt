package com.kuralpay.core.dedup

import com.kuralpay.domain.Payment
import com.kuralpay.domain.SourceApp
import com.kuralpay.domain.SourceType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Test
import java.math.BigDecimal

class DedupEngineTest {

    private val engine = DedupEngine()

    private fun payment(
        id: Long = 0,
        amount: String = "500",
        name: String? = null,
        vpa: String? = null,
        utr: String? = null,
        app: SourceApp = SourceApp.GPAY,
        type: SourceType = SourceType.NOTIFICATION,
        at: Long = 1_000_000L,
    ) = Payment(
        id = id,
        amount = BigDecimal(amount).setScale(2),
        senderName = name,
        senderVpa = vpa,
        utr = utr,
        sourceApp = app,
        sourceType = type,
        rawText = "",
        timestamp = at,
    )

    @Test
    fun `same utr is a duplicate regardless of time and sender`() {
        val stored = payment(id = 1, utr = "412345678901", name = "Ramesh", at = 0)
        val candidate = payment(utr = "412345678901", vpa = "x@ybl", app = SourceApp.OTHER, at = 10_000_000)
        assertSame(stored, engine.findDuplicate(candidate, listOf(stored)))
    }

    @Test
    fun `different utrs are never duplicates`() {
        val stored = payment(id = 1, utr = "412345678901", name = "Ramesh")
        val candidate = payment(utr = "412345678902", name = "Ramesh")
        assertNull(engine.findDuplicate(candidate, listOf(stored)))
    }

    @Test
    fun `same name and amount within the window is a duplicate`() {
        val stored = payment(id = 1, name = "Ramesh Kumar", at = 1_000_000)
        val candidate = payment(name = "RAMESH  KUMAR", app = SourceApp.OTHER, at = 1_000_000 + 60_000)
        assertSame(stored, engine.findDuplicate(candidate, listOf(stored)))
    }

    @Test
    fun `outside the window is a new payment`() {
        val stored = payment(id = 1, name = "Ramesh", at = 1_000_000)
        val candidate = payment(name = "Ramesh", at = 1_000_000 + DedupEngine.WINDOW_MS + 1)
        assertNull(engine.findDuplicate(candidate, listOf(stored)))
    }

    @Test
    fun `different amount is a new payment`() {
        val stored = payment(id = 1, amount = "500", name = "Ramesh")
        val candidate = payment(amount = "500.01", name = "Ramesh")
        assertNull(engine.findDuplicate(candidate, listOf(stored)))
    }

    @Test
    fun `amount scale does not matter`() {
        val stored = payment(id = 1, amount = "500", name = "Ramesh")
        val candidate = stored.copy(id = 0, amount = BigDecimal("500.0"))
        assertSame(stored, engine.findDuplicate(candidate, listOf(stored)))
    }

    @Test
    fun `different names never match`() {
        val stored = payment(id = 1, name = "Ramesh")
        val candidate = payment(name = "Suresh", app = SourceApp.OTHER)
        assertNull(engine.findDuplicate(candidate, listOf(stored)))
    }

    @Test
    fun `different vpas never match`() {
        val stored = payment(id = 1, vpa = "a@ybl", app = SourceApp.PHONEPE)
        val candidate = payment(vpa = "b@ybl", app = SourceApp.OTHER)
        assertNull(engine.findDuplicate(candidate, listOf(stored)))
    }

    @Test
    fun `name from one app and vpa from another is the same payment`() {
        val stored = payment(id = 1, name = "Ramesh", app = SourceApp.GPAY)
        val candidate = payment(vpa = "ramesh@okaxis", app = SourceApp.OTHER)
        assertSame(stored, engine.findDuplicate(candidate, listOf(stored)))
    }

    @Test
    fun `same app with no sender info is kept separate (two ₹10 customers)`() {
        val stored = payment(id = 1, amount = "10", app = SourceApp.PHONEPE)
        val candidate = payment(amount = "10", app = SourceApp.PHONEPE, at = 1_000_000 + 30_000)
        assertNull(engine.findDuplicate(candidate, listOf(stored)))
    }

    @Test
    fun `same app, matching vpa is a duplicate`() {
        val stored = payment(id = 1, vpa = "ramesh@ybl", app = SourceApp.PHONEPE)
        val candidate = payment(vpa = "RAMESH@YBL", app = SourceApp.PHONEPE)
        assertSame(stored, engine.findDuplicate(candidate, listOf(stored)))
    }

    @Test
    fun `closest match in time wins`() {
        val far = payment(id = 1, name = "Ramesh", at = 1_000_000 - 100_000)
        val near = payment(id = 2, name = "Ramesh", at = 1_000_000 - 5_000)
        assertSame(near, engine.findDuplicate(payment(name = "Ramesh"), listOf(far, near)))
    }

    @Test
    fun `late bank sms within 10 minutes matches the notification`() {
        val notification = payment(id = 1, name = "Ramesh", app = SourceApp.GPAY, at = 1_000_000)
        val sms = payment(
            vpa = "ramesh@okaxis",
            app = SourceApp.BANK_SMS,
            type = SourceType.SMS,
            at = 1_000_000 + 6 * 60_000,
        )
        assertSame(notification, engine.findDuplicate(sms, listOf(notification)))
    }

    @Test
    fun `bank sms after 10 minutes is a new payment`() {
        val notification = payment(id = 1, name = "Ramesh", at = 1_000_000)
        val sms = payment(
            vpa = "ramesh@okaxis",
            app = SourceApp.BANK_SMS,
            type = SourceType.SMS,
            at = 1_000_000 + DedupEngine.CROSS_TYPE_WINDOW_MS + 1,
        )
        assertNull(engine.findDuplicate(sms, listOf(notification)))
    }

    @Test
    fun `two notifications 6 minutes apart stay separate`() {
        val first = payment(id = 1, name = "Ramesh", at = 1_000_000)
        val second = payment(name = "Ramesh", app = SourceApp.OTHER, at = 1_000_000 + 6 * 60_000)
        assertNull(engine.findDuplicate(second, listOf(first)))
    }

    @Test
    fun `merge fills missing fields and keeps known ones`() {
        val stored = payment(id = 7, name = "Ramesh", vpa = null, utr = null)
        val candidate = payment(name = "Someone Else", vpa = "ramesh@okaxis", utr = "412345678901")
        val merged = engine.merge(stored, candidate)
        assertEquals(7L, merged.id)
        assertEquals("Ramesh", merged.senderName)
        assertEquals("ramesh@okaxis", merged.senderVpa)
        assertEquals("412345678901", merged.utr)
    }
}
