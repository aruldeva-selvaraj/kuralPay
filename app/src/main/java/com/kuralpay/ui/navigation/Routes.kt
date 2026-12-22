package com.kuralpay.ui.navigation

import androidx.annotation.StringRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.BugReport
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.ui.graphics.vector.ImageVector
import com.kuralpay.BuildConfig
import com.kuralpay.R
import kotlinx.serialization.Serializable
import kotlin.reflect.KClass

// Type-safe navigation routes (Navigation Compose 2.8+).
@Serializable data object OnboardingRoute
@Serializable data object DashboardRoute
@Serializable data object HistoryRoute
@Serializable data object SettingsRoute
@Serializable data object DebugRoute

// Settings sub-screens (no bottom bar, back arrow instead).
@Serializable data object SettingsVoiceRoute
@Serializable data object SettingsFiltersRoute
@Serializable data object SettingsAppsRoute
@Serializable data object SettingsPrivacyRoute
@Serializable data object SettingsReliabilityRoute
@Serializable data object SettingsSmsRoute
@Serializable data object SettingsAboutRoute

/** Bottom navigation tabs. The Debug tab only exists in debug builds. */
enum class TopLevelDestination(
    val route: Any,
    val routeClass: KClass<*>,
    @StringRes val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
) {
    DASHBOARD(DashboardRoute, DashboardRoute::class, R.string.nav_dashboard, Icons.Filled.Home, Icons.Outlined.Home),
    HISTORY(HistoryRoute, HistoryRoute::class, R.string.nav_history, Icons.Filled.History, Icons.Outlined.History),
    SETTINGS(SettingsRoute, SettingsRoute::class, R.string.nav_settings, Icons.Filled.Settings, Icons.Outlined.Settings),
    DEBUG(DebugRoute, DebugRoute::class, R.string.nav_debug, Icons.Filled.BugReport, Icons.Outlined.BugReport),
    ;

    companion object {
        val visible: List<TopLevelDestination> =
            entries.filter { it != DEBUG || BuildConfig.DEBUG }
    }
}
