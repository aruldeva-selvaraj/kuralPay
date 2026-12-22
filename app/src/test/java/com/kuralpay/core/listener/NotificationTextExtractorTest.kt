package com.kuralpay.core.listener

import org.junit.Assert.assertEquals
import org.junit.Test

class NotificationTextExtractorTest {

    @Test
    fun `title and body are joined on separate lines`() {
        val result = NotificationTextExtractor.combine(
            snapshot(title = "Ramesh Kumar", text = "Paid you ₹500"),
        )
        assertEquals("Ramesh Kumar\nPaid you ₹500", result)
    }

    @Test
    fun `big text is preferred and short text inside it is dropped`() {
        val result = NotificationTextExtractor.combine(
            snapshot(
                title = "Money received",
                text = "Received ₹500 from",
                bigText = "Received ₹500 from Ramesh Kumar. UPI Ref 412345678901",
            ),
        )
        assertEquals("Money received\nReceived ₹500 from Ramesh Kumar. UPI Ref 412345678901", result)
    }

    @Test
    fun `title contained in body is not repeated`() {
        val result = NotificationTextExtractor.combine(
            snapshot(title = "₹500 received", text = "₹500 received from Ramesh"),
        )
        assertEquals("₹500 received from Ramesh", result)
    }

    @Test
    fun `inbox style lines are included`() {
        val result = NotificationTextExtractor.combine(
            snapshot(
                title = "2 payments",
                textLines = listOf("Ramesh paid you ₹10", "Suresh paid you ₹20"),
            ),
        )
        assertEquals("2 payments\nRamesh paid you ₹10\nSuresh paid you ₹20", result)
    }

    @Test
    fun `ticker is used only when there is nothing else`() {
        assertEquals(
            "Received ₹5 from Arun",
            NotificationTextExtractor.combine(snapshot(ticker = "Received ₹5 from Arun")),
        )
        assertEquals(
            "Title",
            NotificationTextExtractor.combine(snapshot(title = "Title", ticker = "Ticker")),
        )
    }

    @Test
    fun `non-breaking spaces, zero-width chars and repeated spaces are normalized`() {
        val result = NotificationTextExtractor.combine(
            snapshot(text = "Received ₹ 500   from​ Ramesh  "),
        )
        assertEquals("Received ₹ 500 from Ramesh", result)
    }

    @Test
    fun `blank fields produce empty text`() {
        assertEquals("", NotificationTextExtractor.combine(snapshot(title = "  ", text = "​")))
    }
}
