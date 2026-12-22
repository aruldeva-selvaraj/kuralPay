package com.kuralpay.core.announcer

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.Build
import android.util.Log
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.ceil

/** Shared audio attributes for the chime and the voice. */
object AudioOutput {
    /**
     * Navigation-guidance usage plays on the media stream and is heard in silent/vibrate
     * mode, like a soundbox, and briefly ducks music instead of stopping it.
     */
    val attributes: AudioAttributes = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_ASSISTANCE_NAVIGATION_GUIDANCE)
        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
        .build()

    /** The stream that USAGE_ASSISTANCE_NAVIGATION_GUIDANCE maps to. */
    const val STREAM = AudioManager.STREAM_MUSIC
}

/** Audio focus and temporary volume boost around one announcement. */
@Singleton
class AudioController @Inject constructor(
    @ApplicationContext context: Context,
) {
    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private val noOpFocusListener = AudioManager.OnAudioFocusChangeListener { }

    /**
     * Runs [block] with transient (ducking) audio focus and, if [boostPercent] > 0,
     * the media volume raised to at least that % of max. Everything is restored afterwards.
     * The announcement plays even if focus is denied: a missed payment is worse.
     */
    suspend fun <T> withFocusAndVolume(boostPercent: Int, block: suspend () -> T): T {
        val focus = requestFocus()
        val restoreVolume = boostVolume(boostPercent)
        try {
            return block()
        } finally {
            restoreVolume?.invoke()
            abandonFocus(focus)
        }
    }

    private fun requestFocus(): Any? = try {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
                .setAudioAttributes(AudioOutput.attributes)
                .setOnAudioFocusChangeListener(noOpFocusListener)
                .build()
                .also { audioManager.requestAudioFocus(it) }
        } else {
            @Suppress("DEPRECATION")
            audioManager.requestAudioFocus(
                noOpFocusListener,
                AudioOutput.STREAM,
                AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK,
            )
            noOpFocusListener
        }
    } catch (e: RuntimeException) {
        Log.w(TAG, "Audio focus request failed", e)
        null
    }

    private fun abandonFocus(focus: Any?) {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && focus is AudioFocusRequest) {
                audioManager.abandonAudioFocusRequest(focus)
            } else if (focus != null) {
                @Suppress("DEPRECATION")
                audioManager.abandonAudioFocus(noOpFocusListener)
            }
        } catch (e: RuntimeException) {
            Log.w(TAG, "Abandon audio focus failed", e)
        }
    }

    /** @return a function that restores the previous volume, or null if nothing changed. */
    private fun boostVolume(percent: Int): (() -> Unit)? {
        if (percent <= 0) return null
        return try {
            val max = audioManager.getStreamMaxVolume(AudioOutput.STREAM)
            val target = ceil(max * percent.coerceAtMost(100) / 100.0).toInt()
            val current = audioManager.getStreamVolume(AudioOutput.STREAM)
            if (current >= target) return null
            audioManager.setStreamVolume(AudioOutput.STREAM, target, 0)
            val restore: () -> Unit = {
                runCatching { audioManager.setStreamVolume(AudioOutput.STREAM, current, 0) }
            }
            restore
        } catch (e: SecurityException) {
            // E.g. Do Not Disturb policy on some devices.
            Log.w(TAG, "Volume boost not allowed", e)
            null
        }
    }

    private companion object {
        const val TAG = "KuralAudio"
    }
}
