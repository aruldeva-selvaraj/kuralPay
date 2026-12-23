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
    fun `fromPackage maps merchant apps`() {
        assertEquals(SourceApp.GPAY_BUSINESS, SourceApp.fromPackage("com.google.android.apps.nbu.paisa.merchant"))
        assertEquals(SourceApp.PHONEPE_BUSINESS, SourceApp.fromPackage("com.phonepe.app.business"))
        assertEquals(SourceApp.PAYTM_BUSINESS, SourceApp.fromPackage("com.paytm.business"))
    }

    @Test
    fun `allowlist is the defaults until the user saves one`() {
        assertEquals(SourceApp.defaultAllowlist, SourceApp.resolveAllowlist(saved = null, seenDefaults = null))
    }

    @Test
    fun `a list saved by 1_0_0 gains the new business apps`() {
        val saved = SourceApp.legacyDefaultAllowlist - "com.whatsapp"
        val resolved = SourceApp.resolveAllowlist(saved, seenDefaults = null)
        assertTrue("com.phonepe.app.business" in resolved)
        assertTrue("com.google.android.apps.nbu.paisa.merchant" in resolved)
        assertFalse("user's choice is kept", "com.whatsapp" in resolved)
    }

    @Test
    fun `an app switched off after the upgrade stays off`() {
        val saved = SourceApp.defaultAllowlist - "com.paytm.business"
        val resolved = SourceApp.resolveAllowlist(saved, seenDefaults = SourceApp.defaultAllowlist)
        assertFalse("com.paytm.business" in resolved)
    }

    @Test
    fun `custom bank apps in the saved list are kept`() {
        val saved = setOf("com.example.bank")
        val resolved = SourceApp.resolveAllowlist(saved, seenDefaults = SourceApp.defaultAllowlist)
        assertEquals(saved, resolved)
    }

    @Test
    fun `fromPackage falls back to OTHER for unknown apps`() {
        assertEquals(SourceApp.OTHER, SourceApp.fromPackage("com.example.bank"))
    }

    @Test
    fun `default allowlist has every app package and no null entries`() {
        val allowlist = SourceApp.defaultAllowlist
        assertEquals(12, allowlist.size)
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
