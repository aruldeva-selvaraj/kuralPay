package com.kuralpay.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kuralpay.core.apps.InstalledApp
import com.kuralpay.core.apps.InstalledApps
import com.kuralpay.data.prefs.SettingsRepository
import com.kuralpay.domain.SourceApp
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class KnownAppRow(val app: SourceApp, val packageName: String, val installed: Boolean, val enabled: Boolean)
data class CustomAppRow(val packageName: String, val label: String)

data class AppsUiState(
    val loading: Boolean = true,
    val known: List<KnownAppRow> = emptyList(),
    /** Extra apps the user added (typically bank apps). */
    val custom: List<CustomAppRow> = emptyList(),
    /** Installed apps that can still be added. */
    val addable: List<InstalledApp> = emptyList(),
)

@HiltViewModel
class AppsSettingsViewModel @Inject constructor(
    private val settingsRepository: SettingsRepository,
    installedApps: InstalledApps,
) : ViewModel() {

    private val installed = MutableStateFlow<List<InstalledApp>?>(null)

    init {
        viewModelScope.launch { installed.value = installedApps.launcherApps() }
    }

    val uiState: StateFlow<AppsUiState> = combine(settingsRepository.settings, installed) { settings, apps ->
        if (apps == null) return@combine AppsUiState(loading = true)
        val installedPackages = apps.associateBy { it.packageName }
        val knownPackages = SourceApp.entries.mapNotNull { it.packageName }.toSet()
        val allowed = settings.allowedPackages

        AppsUiState(
            loading = false,
            known = SourceApp.entries.mapNotNull { app ->
                app.packageName?.let { pkg ->
                    KnownAppRow(app, pkg, installed = pkg in installedPackages, enabled = pkg in allowed)
                }
            },
            custom = (allowed - knownPackages)
                .map { pkg -> CustomAppRow(pkg, installedPackages[pkg]?.label ?: pkg) }
                .sortedBy { it.label.lowercase() },
            addable = apps.filter { it.packageName !in knownPackages && it.packageName !in allowed },
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AppsUiState())

    fun setEnabled(packageName: String, enabled: Boolean) {
        viewModelScope.launch {
            val current = settingsRepository.settings.first().allowedPackages
            settingsRepository.setAllowedPackages(if (enabled) current + packageName else current - packageName)
        }
    }
}
