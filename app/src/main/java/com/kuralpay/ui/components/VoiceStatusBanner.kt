package com.kuralpay.ui.components

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.speech.tts.TextToSpeech
import android.util.Log
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.kuralpay.R
import com.kuralpay.core.announcer.VoiceStatus
import com.kuralpay.domain.VoiceLanguage

/** Warns when the chosen voice is missing (English fallback) or TTS is unavailable. Hidden otherwise. */
@Composable
fun VoiceStatusBanner(status: VoiceStatus, modifier: Modifier = Modifier) {
    val message = when (status) {
        is VoiceStatus.Fallback -> stringResource(R.string.voice_missing, stringResource(status.requested.labelRes()))
        VoiceStatus.Unavailable -> stringResource(R.string.voice_unavailable)
        else -> return
    }
    val context = LocalContext.current
    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
    ) {
        Column(modifier = Modifier.padding(start = 16.dp, top = 12.dp, end = 8.dp, bottom = 4.dp)) {
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onErrorContainer,
            )
            TextButton(onClick = { openTtsInstall(context) }) {
                Text(stringResource(R.string.action_install_voice))
            }
        }
    }
}

/** Opens the TTS engine's voice-data installer, falling back to TTS settings. */
fun openTtsInstall(context: Context) {
    val intents = listOf(
        Intent(TextToSpeech.Engine.ACTION_INSTALL_TTS_DATA),
        Intent("com.android.settings.TTS_SETTINGS"),
    )
    for (intent in intents) {
        try {
            context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            return
        } catch (e: ActivityNotFoundException) {
            Log.w("KuralVoice", "No activity for ${intent.action}", e)
        }
    }
}

/** Display label for a language, always in its own script. */
fun VoiceLanguage.labelRes(): Int = when (this) {
    VoiceLanguage.TAMIL -> R.string.language_tamil
    VoiceLanguage.HINDI -> R.string.language_hindi
    VoiceLanguage.ENGLISH -> R.string.language_english
}
