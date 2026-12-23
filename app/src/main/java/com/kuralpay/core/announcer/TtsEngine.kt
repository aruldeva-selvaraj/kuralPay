package com.kuralpay.core.announcer

import android.content.Context
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import com.kuralpay.domain.VoiceLanguage
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Locale
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton

/** Outcome of one [TtsEngine.speak] call. */
enum class SpeakResult {
    /** The sentence was played to the end. */
    DONE,

    /** It could not be played (engine error, stopped). Safe to retry. */
    FAILED,

    /** Accepted but no completion within the timeout. It may still play, so don't retry. */
    TIMED_OUT,
}

/**
 * Coroutine wrapper around Android [TextToSpeech].
 *
 * - One engine for the app's lifetime, created lazily and re-created after errors.
 * - [speak] suspends until the utterance finishes (or fails or times out), which is
 *   what lets the Announcer queue announcements one after another.
 */
@Singleton
class TtsEngine @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private val lock = Mutex()
    private var tts: TextToSpeech? = null

    /** Completes with true when an utterance finished playing, false when it failed or was stopped. */
    private val pending = ConcurrentHashMap<String, CompletableDeferred<Boolean>>()

    private val progressListener = object : UtteranceProgressListener() {
        override fun onStart(utteranceId: String?) = Unit
        override fun onDone(utteranceId: String?) = finish(utteranceId, played = true)

        @Deprecated("Deprecated in Java")
        override fun onError(utteranceId: String?) = finish(utteranceId, played = false)
        override fun onError(utteranceId: String?, errorCode: Int) = finish(utteranceId, played = false)
        override fun onStop(utteranceId: String?, interrupted: Boolean) = finish(utteranceId, played = false)
    }

    private fun finish(utteranceId: String?, played: Boolean) {
        utteranceId?.let { pending.remove(it)?.complete(played) }
    }

    /**
     * Selects [language], falling back to English if that voice isn't installed.
     * @return the language actually in use, or null if TTS is unavailable entirely.
     */
    suspend fun prepare(language: VoiceLanguage): VoiceLanguage? {
        val engine = engine() ?: return null
        if (setLanguage(engine, language)) return language
        if (language != VoiceLanguage.ENGLISH && setLanguage(engine, VoiceLanguage.ENGLISH)) {
            return VoiceLanguage.ENGLISH
        }
        return null
    }

    /** Speaks [text] and suspends until it has played, failed or timed out. */
    suspend fun speak(text: String, rate: Float, pitch: Float): SpeakResult {
        val engine = engine() ?: return SpeakResult.FAILED
        engine.setSpeechRate(rate.coerceIn(0.5f, 2.0f))
        engine.setPitch(pitch.coerceIn(0.5f, 2.0f))

        val id = UUID.randomUUID().toString()
        val done = CompletableDeferred<Boolean>()
        pending[id] = done
        val result = engine.speak(text, TextToSpeech.QUEUE_ADD, null, id)
        if (result != TextToSpeech.SUCCESS) {
            pending.remove(id)
            Log.w(TAG, "speak() returned $result; resetting engine")
            reset()
            return SpeakResult.FAILED
        }
        val played = withTimeoutOrNull(SPEAK_TIMEOUT_MS) { done.await() }
        pending.remove(id)
        return when (played) {
            true -> SpeakResult.DONE
            false -> {
                Log.w(TAG, "Utterance failed or was stopped")
                SpeakResult.FAILED
            }
            null -> {
                Log.w(TAG, "Utterance timed out")
                SpeakResult.TIMED_OUT
            }
        }
    }

    private fun setLanguage(engine: TextToSpeech, language: VoiceLanguage): Boolean {
        val result = engine.setLanguage(Locale.forLanguageTag(language.localeTag))
        return result != TextToSpeech.LANG_MISSING_DATA && result != TextToSpeech.LANG_NOT_SUPPORTED
    }

    private suspend fun engine(): TextToSpeech? = lock.withLock {
        tts?.let { return it }

        val initialized = CompletableDeferred<Boolean>()
        // The engine must be created on a thread with a Looper; init callback comes on main.
        val instance = withContext(Dispatchers.Main) {
            TextToSpeech(context) { status -> initialized.complete(status == TextToSpeech.SUCCESS) }
        }
        val ok = withTimeoutOrNull(INIT_TIMEOUT_MS) { initialized.await() } ?: false
        if (!ok) {
            Log.w(TAG, "TextToSpeech init failed")
            runCatching { instance.shutdown() }
            return null
        }
        instance.setAudioAttributes(AudioOutput.attributes)
        instance.setOnUtteranceProgressListener(progressListener)
        tts = instance
        instance
    }

    private suspend fun reset() = lock.withLock {
        runCatching { tts?.shutdown() }
        tts = null
        pending.values.forEach { it.complete(false) }
        pending.clear()
    }

    private companion object {
        const val TAG = "KuralTts"
        const val INIT_TIMEOUT_MS = 10_000L
        const val SPEAK_TIMEOUT_MS = 20_000L
    }
}
