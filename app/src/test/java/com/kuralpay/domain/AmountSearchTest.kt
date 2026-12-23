package com.kuralpay.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AmountSearchTest {

    @Test
    fun `whole rupees match any paise of that rupee`() {
        assertEquals(50_000L..50_099L, AmountSearch.parse("500"))
    }

    @Test
    fun `decimal amount is exact`() {
        assertEquals(49_950L..49_950L, AmountSearch.parse("499.50"))
        assertEquals(49_950L..49_950L, AmountSearch.parse("499.5"))
    }

    @Test
    fun `rupee sign, rs and commas are ignored`() {
        assertEquals(100_000L..100_099L, AmountSearch.parse("₹1,000"))
        assertEquals(100_000L..100_099L, AmountSearch.parse("Rs. 1000"))
    }

    @Test
    fun `ranges in any form and order`() {
        val expected = 10_000L..50_099L
        assertEquals(expected, AmountSearch.parse("100-500"))
        assertEquals(expected, AmountSearch.parse("100 - 500"))
        assertEquals(expected, AmountSearch.parse("100 to 500"))
        assertEquals(expected, AmountSearch.parse("₹100 – ₹500"))
        assertEquals(expected, AmountSearch.parse("500-100"))
    }

    @Test
    fun `not an amount`() {
        assertNull(AmountSearch.parse(""))
        assertNull(AmountSearch.parse("abc"))
        assertNull(AmountSearch.parse("100-"))
        assertNull(AmountSearch.parse("1-2-3"))
        assertNull(AmountSearch.parse("12.345"))
        assertNull(AmountSearch.parse("12345678901")) // too long; avoids overflow
    }
}
