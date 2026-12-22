package com.kuralpay.ui.onboarding

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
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

/**
 * Onboarding state. Phase 1 handles voice language selection; permission checks
 * (notification access, battery, autostart) are added in Phases 2 and 7.
 */
@HiltViewModel
class OnboardingViewModel @Inject constructor(
    private val settingsRepository: SettingsRepository,
) : ViewModel() {

    val selectedLanguage: StateFlow<VoiceLanguage> = settingsRepository.settings
        .map { it.language }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), Settings().language)

    fun selectLanguage(language: VoiceLanguage) {
        viewModelScope.launch { settingsRepository.setLanguage(language) }
    }
}
