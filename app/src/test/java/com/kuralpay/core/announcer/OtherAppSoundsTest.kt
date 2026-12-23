package com.kuralpay.core.announcer

import android.media.AudioAttributes
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OtherAppSoundsTest {

    @Test
    fun `waits for notification sounds, even if already playing`() {
        assertTrue(
            OtherAppSounds.shouldWaitFor(
                AudioAttributes.USAGE_NOTIFICATION,
                AudioAttributes.CONTENT_TYPE_SONIFICATION,
                playingBeforePayment = true,
            ),
        )
        assertTrue(
            OtherAppSounds.shouldWaitFor(
                AudioAttributes.USAGE_NOTIFICATION_EVENT,
                AudioAttributes.CONTENT_TYPE_UNKNOWN,
                playingBeforePayment = false,
            ),
        )
    }

    @Test
    fun `waits for a payment app speaking its own alert`() {
        // TextToSpeech defaults to USAGE_MEDIA + CONTENT_TYPE_SPEECH.
        assertTrue(
            OtherAppSounds.shouldWaitFor(
                AudioAttributes.USAGE_MEDIA,
                AudioAttributes.CONTENT_TYPE_SPEECH,
                playingBeforePayment = false,
            ),
        )
    }

    @Test
    fun `does not wait for a podcast or video that was already playing`() {
        assertFalse(
            OtherAppSounds.shouldWaitFor(
                AudioAttributes.USAGE_MEDIA,
                AudioAttributes.CONTENT_TYPE_SPEECH,
                playingBeforePayment = true,
            ),
        )
        assertFalse(
            OtherAppSounds.shouldWaitFor(
                AudioAttributes.USAGE_MEDIA,
                AudioAttributes.CONTENT_TYPE_MOVIE,
                playingBeforePayment = true,
            ),
        )
    }

    @Test
    fun `does not wait for music`() {
        assertFalse(
            OtherAppSounds.shouldWaitFor(
                AudioAttributes.USAGE_MEDIA,
                AudioAttributes.CONTENT_TYPE_MUSIC,
                playingBeforePayment = false,
            ),
        )
        assertFalse(
            OtherAppSounds.shouldWaitFor(
                AudioAttributes.USAGE_GAME,
                AudioAttributes.CONTENT_TYPE_SONIFICATION,
                playingBeforePayment = false,
            ),
        )
    }
}
