package com.kuralpay.data.repo

import com.kuralpay.data.db.AmountAt
import org.junit.Assert.assertEquals
import org.junit.Test
import java.math.BigDecimal

class DailyTotalsTest {

    private val days = listOf(1_000L, 2_000L, 3_000L)

    @Test
    fun `amounts land in their day and empty days are zero`() {
        val totals = DailyTotals.group(
            listOf(AmountAt(1_000, 10_000), AmountAt(1_999, 5_050), AmountAt(3_500, 100)),
            days,
        )
        assertEquals(listOf(1_000L, 2_000L, 3_000L), totals.map { it.dayStart })
        assertEquals(0, BigDecimal("150.50").compareTo(totals[0].total))
        assertEquals(0, BigDecimal.ZERO.compareTo(totals[1].total))
        assertEquals(0, BigDecimal("1.00").compareTo(totals[2].total))
    }

    @Test
    fun `amounts before the first day are ignored`() {
        val totals = DailyTotals.group(listOf(AmountAt(999, 10_000)), days)
        assertEquals(0, BigDecimal.ZERO.compareTo(totals.sumOf { it.total }))
    }

    @Test
    fun `no days gives no totals`() {
        assertEquals(emptyList<Any>(), DailyTotals.group(listOf(AmountAt(1, 1)), emptyList()))
    }
}
