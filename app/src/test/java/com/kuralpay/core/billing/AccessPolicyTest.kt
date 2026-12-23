package com.kuralpay.core.billing

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AccessPolicyTest {

    private val day = 24L * 60 * 60 * 1000
    private val installed = 1_000_000_000_000L

    private fun pro(verifiedAt: Long, lifetime: Boolean = false) =
        Entitlement(pro = true, lifetime = lifetime, pending = false, verifiedAt = verifiedAt)

    private val notPro = Entitlement(pro = false, lifetime = false, pending = false, verifiedAt = installed)

    @Test
    fun `new install gets the full 14-day trial`() {
        assertEquals(AccessState.Trial(14), AccessPolicy.state(installed, installed, null))
        assertEquals(AccessState.Trial(14), AccessPolicy.state(installed + 1, installed, notPro))
    }

    @Test
    fun `trial counts down in whole days`() {
        assertEquals(AccessState.Trial(10), AccessPolicy.state(installed + 4 * day, installed, notPro))
        assertEquals(AccessState.Trial(1), AccessPolicy.state(installed + 14 * day - 1, installed, notPro))
    }

    @Test
    fun `after 14 days without Pro announcements stop`() {
        val state = AccessPolicy.state(installed + 14 * day, installed, notPro)
        assertEquals(AccessState.Expired, state)
        assertFalse(state.canAnnounce)
    }

    @Test
    fun `clock set before install still counts as a full trial`() {
        assertEquals(AccessState.Trial(14), AccessPolicy.state(installed - 5 * day, installed, null))
    }

    @Test
    fun `subscriber keeps announcing after the trial`() {
        val now = installed + 100 * day
        val state = AccessPolicy.state(now, installed, pro(verifiedAt = now - day))
        assertEquals(AccessState.Pro(lifetime = false), state)
        assertTrue(state.canAnnounce)
    }

    @Test
    fun `promo-code lifetime is reported as lifetime`() {
        val now = installed + 100 * day
        assertEquals(AccessState.Pro(lifetime = true), AccessPolicy.state(now, installed, pro(now, lifetime = true)))
    }

    @Test
    fun `offline phone keeps Pro for 30 days after the last check, then locks`() {
        val checked = installed + 100 * day
        assertEquals(AccessState.Pro(false), AccessPolicy.state(checked + 30 * day, installed, pro(checked)))
        assertEquals(AccessState.Expired, AccessPolicy.state(checked + 31 * day, installed, pro(checked)))
    }

    @Test
    fun `pending payment after the trial is pending, not Pro`() {
        val pending = notPro.copy(pending = true)
        val state = AccessPolicy.state(installed + 20 * day, installed, pending)
        assertEquals(AccessState.Pending, state)
        assertFalse(state.canAnnounce)
        assertEquals(AccessState.Trial(14, pending = true), AccessPolicy.state(installed, installed, pending))
    }
}
