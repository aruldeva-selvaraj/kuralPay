package com.kuralpay.core.announcer

import android.media.AudioFormat
import android.media.AudioTrack
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.min
import kotlin.math.sin

/**
 * Generates the Kural Pay chime: a short rising two-note bell (A5 then E6).
 * Synthesised in code, so there's no audio asset to ship or license.
 */
object ChimeSynth {

    const val SAMPLE_RATE = 44_100

    private data class Note(val frequency: Double, val durationMs: Int)

    private val notes = listOf(Note(880.0, 170), Note(1318.5, 330))

    val durationMs: Int = notes.sumOf { it.durationMs }

    fun generate(sampleRate: Int = SAMPLE_RATE): ShortArray {
        val out = ShortArray(notes.sumOf { it.durationMs * sampleRate / 1000 })
        var offset = 0
        for (note in notes) {
            val count = note.durationMs * sampleRate / 1000
            val attackSamples = sampleRate * 5 / 1000 // 5 ms fade-in avoids clicks
            for (i in 0 until count) {
                val t = i.toDouble() / sampleRate
                val attack = min(1.0, i.toDouble() / attackSamples)
                val decay = exp(-t * 6.0)
                val releaseSamples = sampleRate * 15 / 1000 // 15 ms fade-out
                val release = min(1.0, (count - i).toDouble() / releaseSamples)
                // Fundamental + soft octave overtone = bell-like.
                val wave = sin(2 * PI * note.frequency * t) + 0.3 * sin(2 * PI * note.frequency * 2 * t)
                val sample = wave / 1.3 * attack * decay * release * PEAK
                out[offset + i] = sample.toInt().toShort()
            }
            offset += count
        }
        return out
    }

    /** 50% of full scale (Short.MAX_VALUE / 2): clearly audible, never clipping. */
    private const val PEAK = 16_383.0
}

@Singleton
class ChimePlayer @Inject constructor() {

    private val pcm: ShortArray by lazy { ChimeSynth.generate() }

    /** Plays the chime and suspends until it has finished. Failures are logged, never thrown. */
    suspend fun play() = playPcm(pcm, ChimeSynth.durationMs)

    /**
     * Plays [durationMs] of silence on the announcement output. Bluetooth speakers sleep when
     * nothing plays and need about a second to wake up; without this they cut off the chime
     * and the start of the amount.
     */
    suspend fun playSilence(durationMs: Int) =
        playPcm(ShortArray(durationMs * ChimeSynth.SAMPLE_RATE / 1000), durationMs)

    private suspend fun playPcm(samples: ShortArray, durationMs: Int) = withContext(Dispatchers.Default) {
        var track: AudioTrack? = null
        try {
            track = AudioTrack.Builder()
                .setAudioAttributes(AudioOutput.attributes)
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(ChimeSynth.SAMPLE_RATE)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build(),
                )
                .setBufferSizeInBytes(samples.size * 2)
                .setTransferMode(AudioTrack.MODE_STATIC)
                .build()
            track.write(samples, 0, samples.size)
            track.play()
            delay(durationMs + 60L)
        } catch (e: Exception) {
            Log.w("KuralChime", "Chime failed", e)
        } finally {
            track?.let {
                runCatching { it.stop() }
                it.release()
            }
        }
    }
}
