package com.kuralpay.ui.onboarding

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kuralpay.R
import com.kuralpay.core.listener.NotificationAccess
import com.kuralpay.core.oem.BatteryOptimization
import com.kuralpay.ui.components.AutostartGuideDialog
import com.kuralpay.ui.components.rememberNotificationAccessRequest
import com.kuralpay.domain.VoiceLanguage
import com.kuralpay.ui.components.labelRes
import com.kuralpay.ui.theme.HealthColors
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private enum class OnboardingPage(
    @StringRes val titleRes: Int,
    @StringRes val bodyRes: Int,
    val icon: ImageVector,
) {
    WELCOME(R.string.onboarding_welcome_title, R.string.onboarding_welcome_body, Icons.AutoMirrored.Filled.VolumeUp),
    ACCESS(R.string.onboarding_access_title, R.string.onboarding_access_body, Icons.Filled.NotificationsActive),
    BATTERY(R.string.onboarding_battery_title, R.string.onboarding_battery_body, Icons.Filled.BatteryChargingFull),
    AUTOSTART(R.string.onboarding_autostart_title, R.string.onboarding_autostart_body, Icons.Filled.RestartAlt),
    VOICE(R.string.onboarding_voice_title, R.string.onboarding_voice_body, Icons.Filled.RecordVoiceOver),
}

/**
 * First-launch walkthrough: notification access (detected on resume) and language choice.
 * The BATTERY page requests the exemption, AUTOSTART shows maker-specific steps,
 * and VOICE can play a test announcement in the chosen language.
 */
@Composable
fun OnboardingScreen(
    onFinished: () -> Unit,
    viewModel: OnboardingViewModel = hiltViewModel(),
) {
    val pages = OnboardingPage.entries
    val pagerState = rememberPagerState(pageCount = { pages.size })
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val selectedLanguage by viewModel.selectedLanguage.collectAsStateWithLifecycle()
    val accessGranted by viewModel.notificationAccessGranted.collectAsStateWithLifecycle()
    val batteryUnrestricted by viewModel.batteryUnrestricted.collectAsStateWithLifecycle()
    var showAutostartGuide by remember { mutableStateOf(false) }
    val accessRequest = rememberNotificationAccessRequest()
    val isLastPage = pagerState.currentPage == pages.lastIndex

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { viewModel.refresh() }

    // First launch: go straight to the notification-access step and ask. The disclosure
    // dialog (with "Agree") still comes first, as Google Play requires, and "Agree" opens
    // the system switch. Saved across rotation so it is asked only once.
    var autoAsked by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        if (autoAsked) return@LaunchedEffect
        autoAsked = true
        delay(AUTO_ASK_DELAY_MS) // let the welcome page appear first
        if (!NotificationAccess.isGranted(context)) {
            pagerState.animateScrollToPage(OnboardingPage.ACCESS.ordinal)
            accessRequest.request()
        }
    }
    // Back from the system screen with access granted: move on to the next step by itself.
    LaunchedEffect(accessGranted) {
        if (accessGranted && pagerState.currentPage == OnboardingPage.ACCESS.ordinal) {
            pagerState.animateScrollToPage(OnboardingPage.ACCESS.ordinal + 1)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .safeDrawingPadding(),
    ) {
        HorizontalPager(
            state = pagerState,
            modifier = Modifier.weight(1f),
        ) { index ->
            val page = pages[index]
            OnboardingPageContent(page = page) {
                when (page) {
                    OnboardingPage.ACCESS -> GrantAction(
                        granted = accessGranted,
                        grantedText = stringResource(R.string.onboarding_access_granted),
                        buttonText = stringResource(R.string.onboarding_access_button),
                        onClick = accessRequest::request,
                    )
                    OnboardingPage.BATTERY -> GrantAction(
                        granted = batteryUnrestricted,
                        grantedText = stringResource(R.string.onboarding_battery_done),
                        buttonText = stringResource(R.string.onboarding_battery_button),
                        onClick = { BatteryOptimization.request(context) },
                    )
                    OnboardingPage.AUTOSTART -> OutlinedButton(onClick = { showAutostartGuide = true }) {
                        Text(stringResource(R.string.onboarding_autostart_button))
                    }
                    OnboardingPage.VOICE -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        LanguagePicker(
                            selected = selectedLanguage,
                            onSelect = viewModel::selectLanguage,
                        )
                        Spacer(Modifier.height(8.dp))
                        OutlinedButton(onClick = viewModel::testVoice) {
                            Icon(Icons.Filled.RecordVoiceOver, contentDescription = null)
                            Spacer(Modifier.size(8.dp))
                            Text(stringResource(R.string.action_test_announcement))
                        }
                    }
                    OnboardingPage.WELCOME -> Unit
                }
            }
        }

        if (showAutostartGuide) {
            AutostartGuideDialog(brand = viewModel.brand, onDismiss = { showAutostartGuide = false })
        }

        PageIndicator(
            count = pages.size,
            current = pagerState.currentPage,
            modifier = Modifier.align(Alignment.CenterHorizontally),
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (pagerState.currentPage == 0) {
                TextButton(onClick = { scope.launch { pagerState.animateScrollToPage(pages.lastIndex) } }) {
                    Text(stringResource(R.string.action_skip))
                }
            } else {
                TextButton(onClick = { scope.launch { pagerState.animateScrollToPage(pagerState.currentPage - 1) } }) {
                    Text(stringResource(R.string.action_back))
                }
            }

            Button(
                onClick = {
                    if (isLastPage) {
                        onFinished()
                    } else {
                        scope.launch { pagerState.animateScrollToPage(pagerState.currentPage + 1) }
                    }
                },
            ) {
                Text(stringResource(if (isLastPage) R.string.action_get_started else R.string.action_next))
            }
        }
    }
}

private const val AUTO_ASK_DELAY_MS = 800L

@Composable
private fun OnboardingPageContent(
    page: OnboardingPage,
    extra: @Composable () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.primaryContainer,
            modifier = Modifier.size(112.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = page.icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(56.dp),
                )
            }
        }
        Spacer(Modifier.height(32.dp))
        Text(
            text = stringResource(page.titleRes),
            style = MaterialTheme.typography.headlineSmall,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(12.dp))
        Text(
            text = stringResource(page.bodyRes),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(24.dp))
        extra()
    }
}

/** Shows a ✓ line once granted, otherwise a button that opens the relevant system screen. */
@Composable
private fun GrantAction(
    granted: Boolean,
    grantedText: String,
    buttonText: String,
    onClick: () -> Unit,
) {
    if (granted) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = Icons.Filled.CheckCircle,
                contentDescription = null,
                tint = HealthColors.Active,
            )
            Spacer(Modifier.size(8.dp))
            Text(text = grantedText, style = MaterialTheme.typography.titleSmall)
        }
    } else {
        Button(onClick = onClick) { Text(buttonText) }
    }
}

@Composable
private fun LanguagePicker(
    selected: VoiceLanguage,
    onSelect: (VoiceLanguage) -> Unit,
) {
    Column(modifier = Modifier.selectableGroup()) {
        VoiceLanguage.entries.forEach { language ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .selectable(
                        selected = language == selected,
                        onClick = { onSelect(language) },
                        role = Role.RadioButton,
                    ),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                RadioButton(selected = language == selected, onClick = null)
                Spacer(Modifier.size(12.dp))
                Text(stringResource(language.labelRes()), style = MaterialTheme.typography.bodyLarge)
            }
        }
    }
}

@Composable
private fun PageIndicator(count: Int, current: Int, modifier: Modifier = Modifier) {
    Row(modifier = modifier, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        repeat(count) { index ->
            val color = if (index == current) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.outlineVariant
            }
            Box(
                modifier = Modifier
                    .size(if (index == current) 10.dp else 8.dp)
                    .background(color, CircleShape),
            )
        }
    }
}
