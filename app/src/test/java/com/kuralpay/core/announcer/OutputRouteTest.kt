package com.kuralpay.core.announcer

import android.media.AudioDeviceInfo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class OutputRouteTest {

    private val speaker = AudioDeviceInfo.TYPE_BUILTIN_SPEAKER
    private val earpiece = AudioDeviceInfo.TYPE_BUILTIN_EARPIECE
    private val a2dp = AudioDeviceInfo.TYPE_BLUETOOTH_A2DP
    private val sco = AudioDeviceInfo.TYPE_BLUETOOTH_SCO
    private val wired = AudioDeviceInfo.TYPE_WIRED_HEADPHONES

    @Test
    fun `phone only plays on the phone speaker`() {
        assertNull(OutputRoute.pick(listOf(earpiece, speaker)))
    }

    @Test
    fun `bluetooth speaker is picked over the phone and wired headphones`() {
        val types = listOf(speaker, wired, sco, a2dp)
        assertEquals(3, OutputRoute.pick(types))
        assertEquals(OutputKind.BLUETOOTH, OutputRoute.kindOf(a2dp))
    }

    @Test
    fun `bluetooth call-only link is not a media speaker`() {
        assertNull(OutputRoute.pick(listOf(speaker, sco)))
        assertEquals(OutputKind.PHONE, OutputRoute.kindOf(sco))
    }

    @Test
    fun `wired headphones are picked when there is no bluetooth`() {
        assertEquals(1, OutputRoute.pick(listOf(speaker, wired)))
        assertEquals(OutputKind.WIRED, OutputRoute.kindOf(wired))
    }

    @Test
    fun `le audio speaker counts as bluetooth`() {
        assertEquals(OutputKind.BLUETOOTH, OutputRoute.kindOf(AudioDeviceInfo.TYPE_BLE_SPEAKER))
    }
}
