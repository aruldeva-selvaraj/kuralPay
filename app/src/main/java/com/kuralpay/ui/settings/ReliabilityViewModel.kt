package com.kuralpay.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kuralpay.core.listener.ListenerHealth
import com.kuralpay.core.listener.ListenerHealthMonitor
import com.kuralpay.core.oem.OemAutostart
import com.kuralpay.core.oem.OemBrand
import com.kuralpay.core.oem.SystemChecks
import com.kuralpay.data.prefs.SettingsRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class ReliabilityUiState(
    val health: ListenerHealth? = null,
    val batteryUnrestricted: Boolean = true,
    val statusNotificationEnabled: Boolean = false,
    val brand: OemBrand = OemBrand.OTHER,
)

@HiltViewModel
class ReliabilityViewModel @Inject constructor(
    private val healthMonitor: ListenerHealthMonitor,
    private val systemChecks: SystemChecks,
    private val settingsRepository: SettingsRepository,
) : ViewModel() {

    private val brand = OemAutostart.current()

    val uiState: StateFlow<ReliabilityUiState> = combine(
        healthMonitor.health,
        systemChecks.batteryUnrestricted,
        settingsRepository.settings,
    ) { health, battery, settings ->
        ReliabilityUiState(health, battery, settings.statusNotificationEnabled, brand)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ReliabilityUiState(brand = brand))

    fun refresh() {
        healthMonitor.refresh()
        systemChecks.refresh()
    }

    fun reconnect() = healthMonitor.reconnect()

    fun setStatusNotification(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setStatusNotificationEnabled(enabled) }
    }
}
