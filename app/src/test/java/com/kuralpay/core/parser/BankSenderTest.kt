package com.kuralpay.core.parser

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BankSenderTest {

    private val parser = TestRules.parser

    @Test
    fun `dlt bank headers are accepted`() {
        listOf("AX-HDFCBK", "VM-SBIUPI", "JM-ICICIT", "AD-KOTAKB-S", "BZ-AXISBK", "hdfcbk", "VK-CANBNK-T").forEach {
            assertTrue(it, parser.isBankSender(it))
        }
    }

    @Test
    fun `phone numbers and short codes are rejected`() {
        listOf("+919876543210", "9876543210", "56161", "").forEach {
            assertFalse(it, parser.isBankSender(it))
        }
    }

    @Test
    fun `non-bank headers are rejected`() {
        listOf("AX-AMAZON", "VK-JIOINF", "JD-SWIGGY", "AD-FLPKRT").forEach {
            assertFalse(it, parser.isBankSender(it))
        }
    }

    @Test
    fun `malformed headers are rejected`() {
        listOf("AX HDFCBK", "AX-HDFC-BANK-LTD", "A-HDFCBK").forEach {
            assertFalse(it, parser.isBankSender(it))
        }
    }
}
