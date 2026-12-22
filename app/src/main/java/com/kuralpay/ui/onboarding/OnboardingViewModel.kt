package com.kuralpay.ui.onboarding

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kuralpay.core.announcer.Announcer
import com.kuralpay.core.listener.ListenerHealthMonitor
import com.kuralpay.core.listener.ListenerStatus
import com.kuralpay.core.oem.OemAutostart
import com.kuralpay.core.oem.OemBrand
import com.kuralpay.core.oem.SystemChecks
import com.kuralpay.data.prefs.SettingsRepository
import com.kuralpay.domain.Settings
import com.kuralpay.domain.VoiceLanguage
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Onboarding state: notification access, battery exemption, autostart guide, voice language. */
@HiltViewModel
class OnboardingViewModel @Inject constructor(
    private val settingsRepository: SettingsRepository,
    private val healthMonitor: ListenerHealthMonitor,
    private val announcer: Announcer,
    private val systemChecks: SystemChecks,
) : ViewModel() {

    val selectedLanguage: StateFlow<VoiceLanguage> = settingsRepository.settings
        .map { it.language }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), Settings().language)

    val notificationAccessGranted: StateFlow<Boolean> = healthMonitor.health
        .map { it.status != ListenerStatus.NO_PERMISSION }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

    fun selectLanguage(language: VoiceLanguage) {
        viewModelScope.launch { settingsRepository.setLanguage(language) }
    }

    val batteryUnrestricted: StateFlow<Boolean> = systemChecks.batteryUnrestricted

    val brand: OemBrand = OemAutostart.current()

    /** Call on resume, after the user comes back from system settings. */
    fun refresh() {
        healthMonitor.refresh()
        systemChecks.refresh()
    }

    /** Plays a sample announcement in the selected language. */
    fun testVoice() = announcer.test()
}
