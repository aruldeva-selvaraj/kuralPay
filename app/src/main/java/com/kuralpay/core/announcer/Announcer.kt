package com.kuralpay.core.announcer

import android.util.Log
import com.kuralpay.core.billing.AccessRepository
import com.kuralpay.core.di.ApplicationScope
import com.kuralpay.core.time.TimeSource
import com.kuralpay.data.prefs.SettingsRepository
import com.kuralpay.data.repo.PaymentRepository
import com.kuralpay.domain.Payment
import com.kuralpay.domain.Settings
import com.kuralpay.domain.SourceApp
import com.kuralpay.domain.SourceType
import com.kuralpay.domain.VoiceLanguage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.math.BigDecimal
import javax.inject.Inject
import javax.inject.Singleton

/** Whether the chosen announcement voice is usable. */
sealed interface VoiceStatus {
    data object Unknown : VoiceStatus
    data class Ready(val language: VoiceLanguage) : VoiceStatus

    /** The chosen voice isn't installed; English is used instead. */
    data class Fallback(val requested: VoiceLanguage) : VoiceStatus

    /** No usable text-to-speech engine on the device. */
    data object Unavailable : VoiceStatus
}

/**
 * Speaks payments out loud, one at a time:
 * wait for the payment app's own alert -> audio focus + volume boost
 * -> (Bluetooth speaker wake-up) -> chime
 * -> sentence (x repeat count) -> restore.
 *
 * Requests go through a single queue consumed by one coroutine, so two payments
 * arriving together are announced back to back, never on top of each other.
 */
@Singleton
class Announcer @Inject constructor(
    private val settingsRepository: SettingsRepository,
    private val paymentRepository: PaymentRepository,
    private val tts: TtsEngine,
    private val chime: ChimePlayer,
    private val audio: AudioController,
    private val access: AccessRepository,
    private val time: TimeSource,
    @ApplicationScope private val scope: CoroutineScope,
) {
    private sealed interface Request {
        data class ForPayment(val payment: Payment) : Request
        data class Replay(val payment: Payment) : Request
        data object Test : Request
    }

    private val queue = Channel<Request>(Channel.UNLIMITED)

    private val _voiceStatus = MutableStateFlow<VoiceStatus>(VoiceStatus.Unknown)
    val voiceStatus: StateFlow<VoiceStatus> = _voiceStatus.asStateFlow()

    init {
        scope.launch {
            for (request in queue) {
                try {
                    play(request)
                } catch (e: Exception) {
                    Log.e(TAG, "Announcement failed", e)
                }
            }
        }
    }

    /** Queues [payment] if the settings and the trial/Pro state allow it. @return the decision taken. */
    suspend fun announce(payment: Payment): AnnounceDecision {
        val settings = settingsRepository.settings.first()
        var decision = AnnouncementPolicy.decide(payment, settings, AnnouncementPolicy.minuteOfDay(time.now()))
        // After the free trial, payments are still saved and shown, but only Pro announces them.
        if (decision == AnnounceDecision.ANNOUNCE && !access.current().canAnnounce) {
            decision = AnnounceDecision.LOCKED
        }
        if (decision == AnnounceDecision.ANNOUNCE) queue.send(Request.ForPayment(payment))
        return decision
    }

    /** Plays a sample announcement in the current language, ignoring filters and quiet hours. */
    fun test() {
        queue.trySend(Request.Test)
    }

    /** Speaks a stored payment again (History "Replay"), ignoring filters; doesn't change its status. */
    fun replay(payment: Payment) {
        queue.trySend(Request.Replay(payment))
    }

    /** Initialises TTS for the chosen language and updates [voiceStatus]. */
    suspend fun checkVoice(): VoiceStatus {
        val language = settingsRepository.settings.first().language
        return resolveVoice(language).second
    }

    private suspend fun play(request: Request) {
        val settings = settingsRepository.settings.first()
        val (spokenLanguage, _) = resolveVoice(settings.language)
        val payment = when (request) {
            is Request.ForPayment -> request.payment
            is Request.Replay -> request.payment
            Request.Test -> samplePayment()
        }

        // A new payment's notification arrives together with the payment app's own sound
        // (GPay Business and PhonePe Business may also speak). Let that finish first.
        if (request is Request.ForPayment) audio.awaitOtherAlertsFinished()

        var spoken = false
        audio.withFocusAndVolume(settings.volumeBoostPercent, settings.pauseMediaDuringAnnouncement) {
            // Wake a sleeping Bluetooth speaker so it doesn't swallow the chime and the amount.
            if (settings.wakeBluetoothSpeaker && audio.currentOutput().kind == OutputKind.BLUETOOTH) {
                chime.playSilence(BLUETOOTH_WAKE_MS)
            }
            chime.play()
            if (spokenLanguage != null) {
                val text = sentenceFor(payment, spokenLanguage, settings)
                repeat(settings.repeatCount.coerceIn(1, 2)) {
                    if (speakWithRetry(text, settings) == SpeakResult.DONE) spoken = true
                }
            }
        }

        // "Announced" in History means the voice really played, not just that we tried.
        if (request is Request.ForPayment && payment.id > 0 && spoken) {
            paymentRepository.markAnnounced(payment.id)
        }
    }

    /**
     * Up to [MAX_SPEAK_ATTEMPTS] tries. After a failure or a timeout the engine has been reset,
     * so each retry builds a fresh one (the phone's voice service may have been killed or be
     * restarting, which usually takes a second or two).
     */
    private suspend fun speakWithRetry(text: String, settings: Settings): SpeakResult {
        var result = tts.speak(text, settings.speechRate, settings.pitch)
        var attempt = 1
        while (result != SpeakResult.DONE && attempt < MAX_SPEAK_ATTEMPTS) {
            Log.w(TAG, "Speech $result; retry $attempt")
            delay(RETRY_DELAY_MS)
            tts.prepare(settings.language)
            result = tts.speak(text, settings.speechRate, settings.pitch)
            attempt++
        }
        return result
    }

    /** @return the language that will actually be spoken (null = none) and the resulting status. */
    private suspend fun resolveVoice(requested: VoiceLanguage): Pair<VoiceLanguage?, VoiceStatus> {
        val used = tts.prepare(requested)
        val status = when (used) {
            null -> VoiceStatus.Unavailable
            requested -> VoiceStatus.Ready(requested)
            else -> VoiceStatus.Fallback(requested)
        }
        _voiceStatus.value = status
        return used to status
    }

    private fun sentenceFor(payment: Payment, language: VoiceLanguage, settings: Settings): String =
        AnnouncementTemplates.build(
            language = language,
            amount = payment.amount,
            senderName = payment.displaySender,
            appName = payment.sourceApp.takeIf { settings.sayAppName && it.packageName != null }?.displayName,
        )

    private fun samplePayment() = Payment(
        amount = BigDecimal("500.00"),
        senderName = "Ramesh",
        senderVpa = null,
        utr = null,
        sourceApp = SourceApp.GPAY,
        sourceType = SourceType.NOTIFICATION,
        rawText = "",
        timestamp = time.now(),
    )

    private companion object {
        const val TAG = "KuralAnnouncer"

        const val MAX_SPEAK_ATTEMPTS = 3
        const val RETRY_DELAY_MS = 800L

        /** Most Bluetooth speakers wake within a second; 1.2 s leaves a margin. */
        const val BLUETOOTH_WAKE_MS = 1_200
    }
}
