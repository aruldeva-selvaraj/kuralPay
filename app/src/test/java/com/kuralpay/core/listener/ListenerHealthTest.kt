package com.kuralpay.core.listener

import com.kuralpay.data.prefs.ListenerHealthData
import org.junit.Assert.assertEquals
import org.junit.Test

class ListenerHealthTest {

    // Persisted flag says connected (stale after a reboot); live state is the truth.
    private val staleData = ListenerHealthData(connected = true, lastConnectedAt = 10, lastEventAt = 20)

    @Test
    fun `no permission wins over everything`() {
        assertEquals(ListenerStatus.NO_PERMISSION, ListenerHealth.resolve(false, true, staleData).status)
    }

    @Test
    fun `live connection means active`() {
        val health = ListenerHealth.resolve(true, true, staleData)
        assertEquals(ListenerStatus.ACTIVE, health.status)
        assertEquals(10L, health.lastConnectedAt)
        assertEquals(20L, health.lastEventAt)
    }

    @Test
    fun `stale persisted flag does not count as connected`() {
        assertEquals(ListenerStatus.DISCONNECTED, ListenerHealth.resolve(true, false, staleData).status)
    }
}
