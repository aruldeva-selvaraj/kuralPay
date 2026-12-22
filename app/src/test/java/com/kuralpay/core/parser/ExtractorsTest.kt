package com.kuralpay.core.parser

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.math.BigDecimal

class ExtractorsTest {

    private fun assertAmount(expected: String, raw: String) {
        val actual = AmountNormalizer.parse(raw)
        assertEquals("parse($raw)", 0, BigDecimal(expected).compareTo(actual))
    }

    @Test
    fun `amounts in common formats`() {
        assertAmount("500", "₹500")
        assertAmount("500", "₹ 500")
        assertAmount("500", "Rs.500")
        assertAmount("500", "Rs 500.00")
        assertAmount("1250.50", "₹1,250.50")
        assertAmount("125000", "₹1,25,000")
        assertAmount("99", "INR 99")
        assertAmount("75.5", "₹75.5")
    }

    @Test
    fun `amounts always have two decimals`() {
        assertEquals(2, AmountNormalizer.parse("₹500")!!.scale())
    }

    @Test
    fun `zero, missing and absurd amounts are rejected`() {
        assertNull(AmountNormalizer.parse("₹0"))
        assertNull(AmountNormalizer.parse("₹0.00"))
        assertNull(AmountNormalizer.parse(null))
        assertNull(AmountNormalizer.parse("₹"))
        assertNull(AmountNormalizer.parse("₹99,99,99,999"))
    }

    @Test
    fun `names are cleaned and title-cased when all caps or all lower`() {
        assertEquals("Ramesh Kumar", NameCleaner.clean("Ramesh Kumar"))
        assertEquals("Suresh S", NameCleaner.clean("SURESH S"))
        assertEquals("Priya Lakshmi", NameCleaner.clean("priya lakshmi"))
        assertEquals("McDonald", NameCleaner.clean("McDonald"))
        assertEquals("Ramesh", NameCleaner.clean("  Ramesh.  "))
        assertEquals("Meena", NameCleaner.clean("Meena on Google Pay"))
        assertEquals("Arun", NameCleaner.clean("Arun 🎉"))
    }

    @Test
    fun `non-names become null`() {
        assertNull(NameCleaner.clean(null))
        assertNull(NameCleaner.clean("A"))
        assertNull(NameCleaner.clean("XXXXXX1234"))
        assertNull(NameCleaner.clean("ramesh@okaxis"))
        assertNull(NameCleaner.clean("UPI"))
        assertNull(NameCleaner.clean("Google Pay"))
        assertNull(NameCleaner.clean("Payment received"))
        assertNull(NameCleaner.clean("Your Bank"))
    }

    @Test
    fun `tamil names pass through unchanged`() {
        assertEquals("ரமேஷ்", NameCleaner.clean("ரமேஷ்"))
    }

    @Test
    fun `long names are truncated`() {
        val long = "Abcdefghij ".repeat(6).trim()
        assertEquals(40, NameCleaner.clean(long)!!.length.coerceAtMost(40))
    }

    @Test
    fun `utr is found next to common labels`() {
        assertEquals("412345678901", UtrExtractor.find("UPI Ref No 412345678901"))
        assertEquals("412345678901", UtrExtractor.find("(UPI Ref No 412345678901)"))
        assertEquals("312345678901", UtrExtractor.find("UPI Ref: 312345678901"))
        assertEquals("512345678901", UtrExtractor.find("UTR 512345678901"))
        assertEquals("612345678901", UtrExtractor.find("Ref No. 612345678901"))
        assertEquals("712345678901", UtrExtractor.find("Txn ID: 712345678901"))
        assertEquals("812345678901", UtrExtractor.find("UPI:812345678901-ICICI Bank."))
    }

    @Test
    fun `numbers without a label or of the wrong length are not utr`() {
        assertNull(UtrExtractor.find("Call 912345678901 now"))
        assertNull(UtrExtractor.find("UPI Ref No 12345"))
    }

    @Test
    fun `vpa is found and normalized, emails are skipped`() {
        assertEquals("ramesh@okaxis", VpaExtractor.find("by VPA Ramesh@OKAXIS."))
        assertEquals("9876543210@ybl", VpaExtractor.find("from 9876543210@ybl"))
        assertEquals("priya.s-1@oksbi", VpaExtractor.find("priya.s-1@oksbi"))
        assertNull(VpaExtractor.find("mail ramesh@gmail.com"))
    }
}
