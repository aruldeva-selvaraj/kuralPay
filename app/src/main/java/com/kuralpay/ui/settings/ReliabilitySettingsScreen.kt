package com.kuralpay.ui.settings

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kuralpay.R
import com.kuralpay.core.listener.ListenerStatus
import com.kuralpay.ui.components.rememberNotificationAccessRequest
import com.kuralpay.core.oem.BatteryOptimization
import com.kuralpay.core.oem.OemAutostart
import com.kuralpay.ui.components.AutostartGuideDialog
import com.kuralpay.ui.components.KuralScreenScaffold
import com.kuralpay.ui.components.ListenerHealthCard
import com.kuralpay.ui.theme.HealthColors

@Composable
fun ReliabilitySettingsScreen(
    onBack: () -> Unit,
    viewModel: ReliabilityViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var showGuide by remember { mutableStateOf(false) }
    val accessRequest = rememberNotificationAccessRequest()

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { viewModel.refresh() }

    // Android 13+: the status notification needs the notification permission.
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted -> if (granted) viewModel.setStatusNotification(true) }

    KuralScreenScaffold(title = stringResource(R.string.settings_section_reliability), onBack = onBack) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState()),
        ) {
            state.health?.let { health ->
                ListenerHealthCard(
                    health = health,
                    onFix = {
                        when (health.status) {
                            ListenerStatus.NO_PERMISSION -> accessRequest.request()
                            ListenerStatus.DISCONNECTED -> viewModel.reconnect()
                            ListenerStatus.ACTIVE -> Unit
                        }
                    },
                    modifier = Modifier.padding(16.dp),
                )
            }

            StatusRow(
                icon = Icons.Filled.BatteryChargingFull,
                title = stringResource(R.string.reliability_battery_title),
                description = stringResource(
                    if (state.batteryUnrestricted) R.string.reliability_battery_ok else R.string.reliability_battery_bad,
                ),
                ok = state.batteryUnrestricted,
                onClick = { BatteryOptimization.request(context) },
            )
            HorizontalDivider()
            ListItem(
                leadingContent = { Icon(Icons.Filled.RestartAlt, contentDescription = null) },
                headlineContent = {
                    Text(stringResource(R.string.reliability_autostart_title, OemAutostart.deviceMakerName()))
                },
                supportingContent = { Text(stringResource(R.string.reliability_autostart_desc)) },
                modifier = Modifier.clickable { showGuide = true },
            )
            HorizontalDivider()
            SwitchRow(
                title = stringResource(R.string.reliability_status_notification),
                description = stringResource(R.string.reliability_status_notification_desc),
                checked = state.statusNotificationEnabled,
                onCheckedChange = { enabled ->
                    if (enabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    } else {
                        viewModel.setStatusNotification(enabled)
                    }
                },
            )
            HorizontalDivider()
            ListItem(
                leadingContent = { Icon(Icons.Filled.Sync, contentDescription = null) },
                headlineContent = { Text(stringResource(R.string.reliability_reconnect)) },
                supportingContent = { Text(stringResource(R.string.reliability_reconnect_desc)) },
                modifier = Modifier.clickable { viewModel.reconnect() },
            )
            ListItem(
                leadingContent = { Icon(Icons.Filled.NotificationsActive, contentDescription = null) },
                headlineContent = { Text(stringResource(R.string.reliability_access_title)) },
                supportingContent = { Text(stringResource(R.string.reliability_access_desc)) },
                modifier = Modifier.clickable { accessRequest.request() },
            )
        }
    }

    if (showGuide) {
        AutostartGuideDialog(brand = state.brand, onDismiss = { showGuide = false })
    }
}

@Composable
private fun StatusRow(
    icon: ImageVector,
    title: String,
    description: String,
    ok: Boolean,
    onClick: () -> Unit,
) {
    ListItem(
        leadingContent = { Icon(icon, contentDescription = null) },
        headlineContent = { Text(title) },
        supportingContent = { Text(description) },
        trailingContent = {
            Icon(
                imageVector = if (ok) Icons.Filled.CheckCircle else Icons.Filled.Warning,
                contentDescription = null,
                tint = if (ok) HealthColors.Active else HealthColors.Warning,
            )
        },
        modifier = Modifier.clickable(onClick = onClick),
    )
}
