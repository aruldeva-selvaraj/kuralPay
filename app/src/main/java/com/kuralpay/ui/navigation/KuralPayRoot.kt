package com.kuralpay.ui.navigation

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.navigation.NavDestination
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.kuralpay.BuildConfig
import com.kuralpay.ui.dashboard.DashboardScreen
import com.kuralpay.ui.history.HistoryScreen
import com.kuralpay.ui.onboarding.OnboardingScreen
import com.kuralpay.ui.pro.ProScreen
import com.kuralpay.ui.settings.AboutScreen
import com.kuralpay.ui.settings.AppsSettingsScreen
import com.kuralpay.ui.settings.FilterSettingsScreen
import com.kuralpay.ui.settings.PrivacySettingsScreen
import com.kuralpay.ui.settings.ReliabilitySettingsScreen
import com.kuralpay.ui.settings.SettingsScreen
import com.kuralpay.ui.settings.SettingsSection
import com.kuralpay.ui.settings.SmsSettingsScreen
import com.kuralpay.ui.settings.VoiceSettingsScreen

/**
 * Root composable: owns the NavController, the bottom navigation bar and the nav graph.
 *
 * @param onboardingCompleted Read once to choose the start destination.
 * @param onOnboardingFinished Persists the onboarding flag.
 */
@Composable
fun KuralPayRoot(
    onboardingCompleted: Boolean,
    onOnboardingFinished: () -> Unit,
) {
    val navController = rememberNavController()
    // Fixed for the lifetime of this NavHost so a later settings change can't reset the back stack.
    val startDestination: Any = remember { if (onboardingCompleted) DashboardRoute else OnboardingRoute }

    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = backStackEntry?.destination
    val showBottomBar = TopLevelDestination.visible.any { currentDestination.isOn(it) }

    Scaffold(
        // Each screen handles its own top insets (TopAppBar) so they aren't applied twice.
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        bottomBar = {
            if (showBottomBar) {
                KuralBottomBar(navController = navController, currentDestination = currentDestination)
            }
        },
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = startDestination,
            modifier = Modifier.padding(innerPadding),
        ) {
            composable<OnboardingRoute> {
                OnboardingScreen(
                    onFinished = {
                        onOnboardingFinished()
                        navController.navigate(DashboardRoute) {
                            popUpTo(OnboardingRoute) { inclusive = true }
                        }
                    },
                )
            }
            composable<DashboardRoute> { DashboardScreen(onOpenPro = { navController.navigate(SettingsProRoute) }) }
            composable<HistoryRoute> { HistoryScreen() }
            composable<SettingsRoute> {
                SettingsScreen(
                    onOpen = { section ->
                        navController.navigate(
                            when (section) {
                                SettingsSection.VOICE -> SettingsVoiceRoute
                                SettingsSection.FILTERS -> SettingsFiltersRoute
                                SettingsSection.APPS -> SettingsAppsRoute
                                SettingsSection.RELIABILITY -> SettingsReliabilityRoute
                                SettingsSection.SMS -> SettingsSmsRoute
                                SettingsSection.ABOUT -> SettingsAboutRoute
                                SettingsSection.PRIVACY -> SettingsPrivacyRoute
                                SettingsSection.PRO -> SettingsProRoute
                            },
                        )
                    },
                )
            }
            val back: () -> Unit = { navController.popBackStack() }
            composable<SettingsVoiceRoute> { VoiceSettingsScreen(onBack = back) }
            composable<SettingsFiltersRoute> { FilterSettingsScreen(onBack = back) }
            composable<SettingsAppsRoute> { AppsSettingsScreen(onBack = back) }
            composable<SettingsPrivacyRoute> { PrivacySettingsScreen(onBack = back) }
            composable<SettingsReliabilityRoute> { ReliabilitySettingsScreen(onBack = back) }
            composable<SettingsAboutRoute> { AboutScreen(onBack = back) }
            composable<SettingsProRoute> { ProScreen(onBack = back) }
            if (BuildConfig.SMS_SUPPORTED) {
                composable<SettingsSmsRoute> { SmsSettingsScreen(onBack = back) }
            }
        }
    }
}

@Composable
private fun KuralBottomBar(
    navController: NavHostController,
    currentDestination: NavDestination?,
) {
    NavigationBar {
        TopLevelDestination.visible.forEach { destination ->
            val selected = currentDestination.isOn(destination)
            val label = stringResource(destination.labelRes)
            NavigationBarItem(
                selected = selected,
                onClick = {
                    navController.navigate(destination.route) {
                        popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                        launchSingleTop = true
                        restoreState = true
                    }
                },
                icon = {
                    Icon(
                        imageVector = if (selected) destination.selectedIcon else destination.unselectedIcon,
                        contentDescription = null,
                    )
                },
                label = { Text(label) },
            )
        }
    }
}

private fun NavDestination?.isOn(destination: TopLevelDestination): Boolean =
    this?.hierarchy?.any { it.hasRoute(destination.routeClass) } == true
