package com.kuralpay.data.db

import com.kuralpay.domain.Payment
import com.kuralpay.domain.SourceApp
import com.kuralpay.domain.SourceType
import org.junit.Assert.assertEquals
import org.junit.Test
import java.math.BigDecimal

class PaymentMappingTest {

    @Test
    fun `rupees convert to paise exactly`() {
        assertEquals(50_000L, BigDecimal("500").toPaise())
        assertEquals(125_050L, BigDecimal("1250.50").toPaise())
        assertEquals(1L, BigDecimal("0.01").toPaise())
        assertEquals(12_500_000L, BigDecimal("125000").toPaise())
    }

    @Test
    fun `paise convert back with two decimals`() {
        assertEquals(BigDecimal("1250.50"), paiseToRupees(125_050L))
        assertEquals(BigDecimal("0.00"), paiseToRupees(0L))
    }

    @Test
    fun `entity round trip keeps every field`() {
        val payment = Payment(
            id = 3,
            amount = BigDecimal("99.90"),
            senderName = "Ramesh",
            senderVpa = "ramesh@okaxis",
            utr = "412345678901",
            sourceApp = SourceApp.PHONEPE,
            sourceType = SourceType.SMS,
            rawText = "raw",
            timestamp = 123L,
            announced = true,
        )
        assertEquals(payment, payment.toEntity().toDomain())
    }

    @Test
    fun `unknown enum names fall back safely`() {
        val entity = Payment(
            amount = BigDecimal("1.00"), senderName = null, senderVpa = null, utr = null,
            sourceApp = SourceApp.GPAY, sourceType = SourceType.NOTIFICATION, rawText = "", timestamp = 0,
        ).toEntity().copy(sourceApp = "REMOVED_APP", sourceType = "FAX")
        val domain = entity.toDomain()
        assertEquals(SourceApp.OTHER, domain.sourceApp)
        assertEquals(SourceType.NOTIFICATION, domain.sourceType)
    }
}
