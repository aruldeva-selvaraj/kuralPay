package com.kuralpay.core.announcer

import android.annotation.SuppressLint
import android.content.Context
import android.media.AudioAttributes
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.AudioPlaybackConfiguration
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.ceil

/** Shared audio attributes for the chime and the voice. */
object AudioOutput {
    /**
     * Navigation-guidance usage plays on the media stream and is heard in silent/vibrate
     * mode, like a soundbox. Whether music pauses or is lowered is decided by the focus
     * request in [AudioController.withFocusAndVolume].
     */
    val attributes: AudioAttributes = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_ASSISTANCE_NAVIGATION_GUIDANCE)
        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
        .build()

    /** The stream that USAGE_ASSISTANCE_NAVIGATION_GUIDANCE maps to. */
    const val STREAM = AudioManager.STREAM_MUSIC
}

/** Where announcements are heard. */
enum class OutputKind { PHONE, BLUETOOTH, WIRED }

/** The output device media (and so the announcement) plays on; [name] is null when unknown. */
data class AudioOutputDevice(val kind: OutputKind, val name: String? = null)

/**
 * Picks the device that media plays on from the connected outputs. Pure (only int constants),
 * so it is unit-tested on the JVM.
 *
 * Android's media routing prefers Bluetooth (A2DP, LE Audio, hearing aids), then wired / USB,
 * then the phone's own speaker. Bluetooth SCO is left out: it carries calls, not media.
 */
object OutputRoute {

    @SuppressLint("InlinedApi") // Plain int constants; newer ones simply never appear on old phones.
    private val bluetoothTypes = setOf(
        AudioDeviceInfo.TYPE_BLUETOOTH_A2DP,
        AudioDeviceInfo.TYPE_BLE_SPEAKER,
        AudioDeviceInfo.TYPE_BLE_HEADSET,
        AudioDeviceInfo.TYPE_BLE_BROADCAST,
        AudioDeviceInfo.TYPE_HEARING_AID,
    )

    @SuppressLint("InlinedApi")
    private val wiredTypes = setOf(
        AudioDeviceInfo.TYPE_WIRED_HEADSET,
        AudioDeviceInfo.TYPE_WIRED_HEADPHONES,
        AudioDeviceInfo.TYPE_USB_HEADSET,
        AudioDeviceInfo.TYPE_USB_DEVICE,
        AudioDeviceInfo.TYPE_AUX_LINE,
        AudioDeviceInfo.TYPE_LINE_ANALOG,
        AudioDeviceInfo.TYPE_LINE_DIGITAL,
    )

    fun kindOf(type: Int): OutputKind = when (type) {
        in bluetoothTypes -> OutputKind.BLUETOOTH
        in wiredTypes -> OutputKind.WIRED
        else -> OutputKind.PHONE
    }

    /** @return the index in [types] of the external device media plays on, or null for the phone speaker. */
    fun pick(types: List<Int>): Int? {
        val bluetooth = types.indexOfFirst { it in bluetoothTypes }
        if (bluetooth >= 0) return bluetooth
        return types.indexOfFirst { it in wiredTypes }.takeIf { it >= 0 }
    }
}

/** Classifies other apps' sounds. Pure (only int constants), so it is unit-tested on the JVM. */
object OtherAppSounds {

    /** Usages of short alert sounds that an announcement should wait for, not talk over. */
    @SuppressLint("InlinedApi") // Plain int constants; only compared on Android 8.0+.
    private val alertUsages = setOf(
        AudioAttributes.USAGE_NOTIFICATION,
        AudioAttributes.USAGE_NOTIFICATION_EVENT,
        AudioAttributes.USAGE_NOTIFICATION_RINGTONE,
        AudioAttributes.USAGE_ASSISTANT,
        AudioAttributes.USAGE_ASSISTANCE_NAVIGATION_GUIDANCE,
    )

    /**
     * True for sounds the announcement should wait for: notification sounds, and speech that
     * started after the payment arrived (a payment app reading out its own alert).
     *
     * Songs, videos and podcasts that were already playing are not waited for; they are
     * paused (or lowered) during the announcement instead.
     */
    fun shouldWaitFor(usage: Int, contentType: Int, playingBeforePayment: Boolean): Boolean = when {
        usage in alertUsages -> true
        contentType == AudioAttributes.CONTENT_TYPE_SPEECH -> !playingBeforePayment
        else -> false
    }
}

/** Audio focus and temporary volume boost around one announcement. */
@Singleton
class AudioController @Inject constructor(
    @ApplicationContext context: Context,
) {
    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private val noOpFocusListener = AudioManager.OnAudioFocusChangeListener { }

    /**
     * Gives the payment app time to play its own notification sound (and voice alert, if it
     * has one) so the announcement isn't drowned out: waits [SETTLE_DELAY_MS], then keeps
     * waiting while another app plays an alert or speech, up to [MAX_WAIT_MS] in total.
     */
    suspend fun awaitOtherAlertsFinished() {
        // Whatever plays right now (a song, a video) started before the payment.
        val playingBefore = activePlayback().toSet()
        delay(SETTLE_DELAY_MS)
        val deadline = SystemClock.elapsedRealtime() + MAX_WAIT_MS - SETTLE_DELAY_MS
        while (SystemClock.elapsedRealtime() < deadline && otherAlertPlaying(playingBefore)) {
            delay(POLL_MS)
        }
    }

    /** Our own chime and voice never play during the wait, so every active player is another app's. */
    private fun otherAlertPlaying(playingBefore: Set<AudioPlaybackConfiguration>): Boolean =
        activePlayback().any {
            val attributes = it.audioAttributes
            OtherAppSounds.shouldWaitFor(attributes.usage, attributes.contentType, it in playingBefore)
        }

    /** The device the announcement will play on right now. */
    fun currentOutput(): AudioOutputDevice {
        val devices = try {
            audioManager.getDevices(AudioManager.GET_DEVICES_OUTPUTS).toList()
        } catch (e: RuntimeException) {
            Log.w(TAG, "Could not list audio outputs", e)
            emptyList()
        }
        val index = OutputRoute.pick(devices.map { it.type }) ?: return AudioOutputDevice(OutputKind.PHONE)
        val device = devices[index]
        val name = device.productName?.toString()?.trim()?.takeIf { it.isNotEmpty() }
        return AudioOutputDevice(OutputRoute.kindOf(device.type), name)
    }

    /** [currentOutput], updated whenever a speaker or headphones connect or disconnect. */
    fun outputChanges(): Flow<AudioOutputDevice> = callbackFlow {
        val callback = object : AudioDeviceCallback() {
            override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>?) {
                trySend(currentOutput())
            }

            override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>?) {
                trySend(currentOutput())
            }
        }
        trySend(currentOutput())
        audioManager.registerAudioDeviceCallback(callback, Handler(Looper.getMainLooper()))
        awaitClose { audioManager.unregisterAudioDeviceCallback(callback) }
    }.distinctUntilChanged()

    private fun activePlayback(): List<AudioPlaybackConfiguration> {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return emptyList()
        return try {
            audioManager.activePlaybackConfigurations
        } catch (e: RuntimeException) {
            Log.w(TAG, "Could not read active playback", e)
            emptyList()
        }
    }

    /**
     * Runs [block] with transient audio focus and, if [boostPercent] > 0, the media volume
     * raised to at least that % of max. Everything is restored afterwards.
     *
     * With [pauseOthers], focus is requested as AUDIOFOCUS_GAIN_TRANSIENT: music and video
     * apps pause, and resume by themselves when focus is given back at the end. Without it,
     * focus is "may duck", so they keep playing at a lower volume.
     *
     * The announcement plays even if focus is denied: a missed payment is worse.
     */
    suspend fun <T> withFocusAndVolume(
        boostPercent: Int,
        pauseOthers: Boolean,
        block: suspend () -> T,
    ): T {
        val mediaWasPlaying = pauseOthers && isMediaPlaying()
        val focus = requestFocus(
            if (pauseOthers) AudioManager.AUDIOFOCUS_GAIN_TRANSIENT else AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK,
        )
        // Give the music app a moment to fade out and pause before the chime starts.
        if (mediaWasPlaying) delay(MEDIA_PAUSE_GRACE_MS)
        val restoreVolume = boostVolume(boostPercent)
        try {
            return block()
        } finally {
            // Volume first, so the resumed song comes back at the user's own volume.
            restoreVolume?.invoke()
            abandonFocus(focus)
        }
    }

    private fun isMediaPlaying(): Boolean = runCatching { audioManager.isMusicActive }.getOrDefault(false)

    private fun requestFocus(gain: Int): Any? = try {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            AudioFocusRequest.Builder(gain)
                .setAudioAttributes(AudioOutput.attributes)
                .setOnAudioFocusChangeListener(noOpFocusListener)
                .build()
                .also { audioManager.requestAudioFocus(it) }
        } else {
            @Suppress("DEPRECATION")
            audioManager.requestAudioFocus(noOpFocusListener, AudioOutput.STREAM, gain)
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
        const val SETTLE_DELAY_MS = 1_500L
        const val MAX_WAIT_MS = 8_000L
        const val POLL_MS = 250L
        const val MEDIA_PAUSE_GRACE_MS = 400L
    }
}
