package com.kuralpay.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kuralpay.core.announcer.Announcer
import com.kuralpay.core.announcer.AudioController
import com.kuralpay.core.announcer.AudioOutputDevice
import com.kuralpay.core.announcer.VoiceStatus
import com.kuralpay.data.prefs.SettingsRepository
import com.kuralpay.data.repo.PaymentRepository
import com.kuralpay.domain.Settings
import com.kuralpay.domain.VoiceLanguage
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Shared by the Voice, Filters and Privacy settings screens. */
@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val settingsRepository: SettingsRepository,
    private val paymentRepository: PaymentRepository,
    private val announcer: Announcer,
    audio: AudioController,
) : ViewModel() {

    /** Null until loaded, so controls never flash default values. */
    val settings: StateFlow<Settings?> = settingsRepository.settings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val voiceStatus: StateFlow<VoiceStatus> = announcer.voiceStatus

    /** Where announcements play right now; updates when a Bluetooth speaker connects or disconnects. */
    val audioOutput: StateFlow<AudioOutputDevice?> = audio.outputChanges()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private fun save(block: suspend SettingsRepository.() -> Unit) {
        viewModelScope.launch { settingsRepository.block() }
    }

    // Voice
    fun setAnnouncementsEnabled(value: Boolean) = save { setAnnouncementsEnabled(value) }
    fun setLanguage(value: VoiceLanguage) {
        viewModelScope.launch {
            settingsRepository.setLanguage(value)
            announcer.checkVoice()
        }
    }
    fun setSpeechRate(value: Float) = save { setSpeechRate(value) }
    fun setPitch(value: Float) = save { setPitch(value) }
    fun setVolumeBoost(value: Int) = save { setVolumeBoostPercent(value) }
    fun setRepeatTwice(value: Boolean) = save { setRepeatCount(if (value) 2 else 1) }
    fun setSayAppName(value: Boolean) = save { setSayAppName(value) }
    fun setPauseMedia(value: Boolean) = save { setPauseMedia(value) }
    fun setWakeBluetoothSpeaker(value: Boolean) = save { setWakeBluetoothSpeaker(value) }
    fun testVoice() = announcer.test()
    fun checkVoice() {
        viewModelScope.launch { announcer.checkVoice() }
    }

    // Filters
    fun setMinimumAmount(value: Int) = save { setMinimumAmount(value) }
    fun setQuietHours(enabled: Boolean, start: Int, end: Int) = save { setQuietHours(enabled, start, end) }

    // SMS (full flavor)
    fun setSmsBackup(value: Boolean) = save { setSmsBackupEnabled(value) }

    // Privacy
    fun clearHistory(onDone: () -> Unit) {
        viewModelScope.launch {
            paymentRepository.clearAll()
            onDone()
        }
    }
}
