package com.kuralpay.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.math.BigDecimal

class SourceAppTest {

    @Test
    fun `fromPackage maps known UPI apps`() {
        assertEquals(SourceApp.GPAY, SourceApp.fromPackage("com.google.android.apps.nbu.paisa.user"))
        assertEquals(SourceApp.PHONEPE, SourceApp.fromPackage("com.phonepe.app"))
        assertEquals(SourceApp.PAYTM, SourceApp.fromPackage("net.one97.paytm"))
        assertEquals(SourceApp.BHIM, SourceApp.fromPackage("in.org.npci.upiapp"))
    }

    @Test
    fun `fromPackage falls back to OTHER for unknown apps`() {
        assertEquals(SourceApp.OTHER, SourceApp.fromPackage("com.example.bank"))
    }

    @Test
    fun `default allowlist has every app package and no null entries`() {
        val allowlist = SourceApp.defaultAllowlist
        assertEquals(9, allowlist.size)
        assertTrue("com.phonepe.app" in allowlist)
        assertFalse(allowlist.any { it.isBlank() })
    }

    @Test
    fun `displaySender prefers name, then VPA username`() {
        val base = Payment(
            amount = BigDecimal("500"),
            senderName = "Ramesh Kumar",
            senderVpa = "ramesh@okaxis",
            utr = null,
            sourceApp = SourceApp.GPAY,
            sourceType = SourceType.NOTIFICATION,
            rawText = "",
            timestamp = 0L,
        )
        assertEquals("Ramesh Kumar", base.displaySender)
        assertEquals("ramesh", base.copy(senderName = " ").displaySender)
        assertNull(base.copy(senderName = null, senderVpa = null).displaySender)
    }

    @Test
    fun `default settings use Tamil and listen to all known apps`() {
        val settings = Settings()
        assertEquals(VoiceLanguage.TAMIL, settings.language)
        assertEquals(SourceApp.defaultAllowlist, settings.allowedPackages)
        assertFalse(settings.onboardingCompleted)
    }
}
