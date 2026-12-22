package com.kuralpay.data.export

import com.kuralpay.domain.Payment
import com.kuralpay.domain.SourceApp
import com.kuralpay.domain.SourceType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.StringWriter
import java.math.BigDecimal
import java.util.Calendar
import java.util.TimeZone

class PaymentCsvTest {

    private val ist: TimeZone = TimeZone.getTimeZone("Asia/Kolkata")

    @Test
    fun `escape quotes only when needed`() {
        assertEquals("Ramesh", PaymentCsv.escape("Ramesh"))
        assertEquals("\"Kumar, R\"", PaymentCsv.escape("Kumar, R"))
        assertEquals("\"say \"\"hi\"\"\"", PaymentCsv.escape("say \"hi\""))
        assertEquals("\"a\nb\"", PaymentCsv.escape("a\nb"))
    }

    @Test
    fun `formula-looking values are neutralised`() {
        assertEquals("'=HYPERLINK(1)", PaymentCsv.escape("=HYPERLINK(1)"))
        assertEquals("'+91", PaymentCsv.escape("+91"))
        assertEquals("'@x", PaymentCsv.escape("@x"))
        assertEquals("'-5", PaymentCsv.escape("-5"))
    }

    @Test
    fun `writes bom, header and rows`() {
        val at = Calendar.getInstance(ist).apply {
            clear()
            set(2026, Calendar.DECEMBER, 23, 9, 5, 7)
        }.timeInMillis
        val payment = Payment(
            amount = BigDecimal("1250.5"),
            senderName = "Ramesh, Kumar",
            senderVpa = "ramesh@okaxis",
            utr = "412345678901",
            sourceApp = SourceApp.GPAY,
            sourceType = SourceType.NOTIFICATION,
            rawText = "ignored",
            timestamp = at,
            announced = true,
        )
        val out = StringWriter()
        PaymentCsv.write(listOf(payment), out, ist)
        val lines = out.toString().split("\r\n")

        assertTrue(lines[0].startsWith("﻿Date,Time,"))
        assertEquals(
            "2026-12-23,09:05:07,1250.50,\"Ramesh, Kumar\",ramesh@okaxis,412345678901,Google Pay,NOTIFICATION,yes",
            lines[1],
        )
        assertEquals("", lines[2]) // trailing CRLF
    }
}
