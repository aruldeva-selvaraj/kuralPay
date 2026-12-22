package com.kuralpay.core.announcer

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class ChimeSynthTest {

    private val pcm = ChimeSynth.generate()

    @Test
    fun `length matches the note durations`() {
        assertEquals(ChimeSynth.durationMs * ChimeSynth.SAMPLE_RATE / 1000, pcm.size)
    }

    @Test
    fun `never clips and is clearly audible`() {
        val peak = pcm.maxOf { abs(it.toInt()) }
        assertTrue("peak $peak should stay below full scale", peak <= Short.MAX_VALUE / 2 + 1)
        assertTrue("peak $peak should be audible", peak > Short.MAX_VALUE / 10)
    }

    @Test
    fun `starts and ends silent (no clicks)`() {
        assertEquals(0, pcm.first().toInt())
        assertTrue(abs(pcm.last().toInt()) < 200)
    }
}
