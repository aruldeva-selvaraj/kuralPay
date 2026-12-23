package com.kuralpay.ui.settings

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.foundation.layout.Column
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kuralpay.R
import com.kuralpay.core.announcer.AudioOutputDevice
import com.kuralpay.core.announcer.OutputKind
import com.kuralpay.domain.VoiceLanguage
import com.kuralpay.ui.components.KuralScreenScaffold
import com.kuralpay.ui.components.VoiceStatusBanner
import com.kuralpay.ui.components.labelRes
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun VoiceSettingsScreen(
    onBack: () -> Unit,
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val voiceStatus by viewModel.voiceStatus.collectAsStateWithLifecycle()
    val audioOutput by viewModel.audioOutput.collectAsStateWithLifecycle()

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { viewModel.checkVoice() }

    KuralScreenScaffold(title = stringResource(R.string.settings_section_voice), onBack = onBack) { padding ->
        val s = settings ?: return@KuralScreenScaffold
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState()),
        ) {
            SwitchRow(
                title = stringResource(R.string.settings_announcements_enabled),
                description = stringResource(R.string.settings_announcements_enabled_desc),
                checked = s.announcementsEnabled,
                onCheckedChange = viewModel::setAnnouncementsEnabled,
            )
            HorizontalDivider()

            VoiceStatusBanner(voiceStatus, modifier = Modifier.padding(16.dp))

            SettingsHeader(stringResource(R.string.settings_language))
            Column(modifier = Modifier.selectableGroup()) {
                VoiceLanguage.entries.forEach { language ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .selectable(
                                selected = s.language == language,
                                onClick = { viewModel.setLanguage(language) },
                                role = Role.RadioButton,
                            )
                            .padding(horizontal = 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(selected = s.language == language, onClick = null)
                        Spacer(Modifier.size(12.dp))
                        Text(stringResource(language.labelRes()), style = MaterialTheme.typography.bodyLarge)
                    }
                }
            }

            SettingSlider(
                title = stringResource(R.string.settings_speech_rate),
                value = s.speechRate,
                valueRange = 0.5f..2.0f,
                steps = 5, // 0.5, 0.75, 1.0, ... 2.0
                valueLabel = { "${String.format(Locale.ROOT, "%.2f", it).trimEnd('0').trimEnd('.')}×" },
                onValueChangeFinished = viewModel::setSpeechRate,
                enabled = s.announcementsEnabled,
            )
            SettingSlider(
                title = stringResource(R.string.settings_pitch),
                value = s.pitch,
                valueRange = 0.5f..2.0f,
                steps = 5,
                valueLabel = { "${String.format(Locale.ROOT, "%.2f", it).trimEnd('0').trimEnd('.')}×" },
                onValueChangeFinished = viewModel::setPitch,
                enabled = s.announcementsEnabled,
            )
            val offLabel = stringResource(R.string.settings_volume_boost_off)
            SettingSlider(
                title = stringResource(R.string.settings_volume_boost),
                description = stringResource(R.string.settings_volume_boost_desc),
                value = s.volumeBoostPercent.toFloat(),
                valueRange = 0f..100f,
                steps = 9, // 0, 10, ... 100
                valueLabel = { if (it.roundToInt() == 0) offLabel else "${it.roundToInt()}%" },
                onValueChangeFinished = { viewModel.setVolumeBoost(it.roundToInt()) },
                enabled = s.announcementsEnabled,
            )

            HorizontalDivider()
            SwitchRow(
                title = stringResource(R.string.settings_repeat),
                description = stringResource(R.string.settings_repeat_desc),
                checked = s.repeatCount >= 2,
                onCheckedChange = viewModel::setRepeatTwice,
                enabled = s.announcementsEnabled,
            )
            SwitchRow(
                title = stringResource(R.string.settings_say_app),
                description = stringResource(R.string.settings_say_app_desc),
                checked = s.sayAppName,
                onCheckedChange = viewModel::setSayAppName,
                enabled = s.announcementsEnabled,
            )
            SwitchRow(
                title = stringResource(R.string.settings_pause_media),
                description = stringResource(R.string.settings_pause_media_desc),
                checked = s.pauseMediaDuringAnnouncement,
                onCheckedChange = viewModel::setPauseMedia,
                enabled = s.announcementsEnabled,
            )

            HorizontalDivider()
            audioOutput?.let { OutputRow(it) }
            SwitchRow(
                title = stringResource(R.string.settings_bt_wake),
                description = stringResource(R.string.settings_bt_wake_desc),
                checked = s.wakeBluetoothSpeaker,
                onCheckedChange = viewModel::setWakeBluetoothSpeaker,
                enabled = s.announcementsEnabled,
            )

            Button(
                onClick = viewModel::testVoice,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
            ) {
                Icon(Icons.Filled.RecordVoiceOver, contentDescription = null)
                Spacer(Modifier.size(8.dp))
                Text(stringResource(R.string.action_test_announcement))
            }
        }
    }
}

/** "Announcements play on: Bluetooth · JBL GO 3", so the shop owner can see where sound goes. */
@Composable
private fun OutputRow(output: AudioOutputDevice) {
    val (icon, label) = when (output.kind) {
        OutputKind.BLUETOOTH -> Icons.Filled.Bluetooth to stringResource(
            R.string.output_bluetooth,
            output.name ?: stringResource(R.string.output_bluetooth_unnamed),
        )
        OutputKind.WIRED -> Icons.Filled.Headphones to stringResource(R.string.output_wired)
        OutputKind.PHONE -> Icons.Filled.PhoneAndroid to stringResource(R.string.output_phone)
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        Spacer(Modifier.size(16.dp))
        Column {
            Text(stringResource(R.string.settings_output_title), style = MaterialTheme.typography.bodyLarge)
            Text(
                label,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
