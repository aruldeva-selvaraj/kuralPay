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

    /**
     * No completion within the timeout (a hung or very slow engine). The utterance was
     * stopped and the engine reset, so it is safe to retry without it playing twice.
     */
    TIMED_OUT,
}

/**
 * Coroutine wrapper around Android [TextToSpeech].
 *
 * - One engine for the app's lifetime, created lazily and re-created after errors.
 * - The chosen language is remembered and re-applied whenever the engine is re-created, so a
 *   rebuilt engine never falls back to the phone's default voice.
 * - An offline voice is preferred: Google's Tamil and Hindi voices can be "network" voices,
 *   which fail without a connection, so the chime plays but no voice follows.
 * - [speak] suspends until the utterance finishes (or fails or times out), which is
 *   what lets the Announcer queue announcements one after another.
 */
@Singleton
class TtsEngine @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private val lock = Mutex()
    private var tts: TextToSpeech? = null

    /** The language last selected by [prepare]; re-applied to a re-created engine. */
    @Volatile private var language: VoiceLanguage? = null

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
        if (setLanguage(engine, language)) {
            this.language = language
            return language
        }
        if (language != VoiceLanguage.ENGLISH && setLanguage(engine, VoiceLanguage.ENGLISH)) {
            this.language = VoiceLanguage.ENGLISH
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
        // FLUSH: the Announcer plays one sentence at a time, so anything still queued inside the
        // engine is stale (for example a sentence that hung earlier) and must not delay this one.
        val result = engine.speak(text, TextToSpeech.QUEUE_FLUSH, null, id)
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
                // A hung engine would stay silent for every later payment too: stop and rebuild it.
                Log.w(TAG, "Utterance timed out; resetting engine")
                runCatching { engine.stop() }
                reset()
                SpeakResult.TIMED_OUT
            }
        }
    }

    private fun setLanguage(engine: TextToSpeech, language: VoiceLanguage): Boolean {
        val locale = Locale.forLanguageTag(language.localeTag)
        val result = engine.setLanguage(locale)
        if (result == TextToSpeech.LANG_MISSING_DATA || result == TextToSpeech.LANG_NOT_SUPPORTED) return false
        preferOfflineVoice(engine, locale)
        return true
    }

    /**
     * Switches to an installed offline voice for [locale] when the current one needs the network.
     * If only network voices exist, the current one stays (nothing better is available).
     */
    private fun preferOfflineVoice(engine: TextToSpeech, locale: Locale) {
        try {
            val current = engine.voice
            if (current != null && !current.isNetworkConnectionRequired) return
            val offline = engine.voices.orEmpty().filter {
                it.locale.language == locale.language &&
                    !it.isNetworkConnectionRequired &&
                    it.features?.contains(TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED) != true
            }
            val best = offline.firstOrNull { it.locale.country == locale.country } ?: offline.firstOrNull() ?: return
            engine.setVoice(best)
        } catch (e: Exception) {
            // Some engines throw on voice queries; the language default still works.
            Log.w(TAG, "Could not choose an offline voice", e)
        }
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
        // A rebuilt engine starts on the phone's default voice: put the chosen language back.
        language?.let { setLanguage(instance, it) }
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
        const val SPEAK_TIMEOUT_MS = 15_000L
    }
}
