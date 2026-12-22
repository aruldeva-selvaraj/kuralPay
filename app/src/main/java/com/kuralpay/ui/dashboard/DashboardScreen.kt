package com.kuralpay.ui.dashboard

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kuralpay.R
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.filled.BatteryAlert
import androidx.compose.ui.Alignment
import com.kuralpay.core.announcer.VoiceStatus
import com.kuralpay.core.oem.BatteryOptimization
import com.kuralpay.ui.components.VoiceStatusBanner
import com.kuralpay.core.listener.ListenerHealth
import com.kuralpay.core.listener.ListenerStatus
import com.kuralpay.ui.components.rememberNotificationAccessRequest
import com.kuralpay.domain.TodaySummary
import com.kuralpay.ui.components.EmptyState
import com.kuralpay.ui.components.KuralScreenScaffold
import com.kuralpay.ui.components.ListenerHealthCard
import com.kuralpay.ui.components.PaymentRow
import com.kuralpay.ui.components.formatRupees
import com.kuralpay.ui.theme.KuralPayTheme

@Composable
fun DashboardScreen(viewModel: DashboardViewModel = hiltViewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val accessRequest = rememberNotificationAccessRequest()

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { viewModel.refresh() }

    DashboardContent(
        state = state,
        onFixListener = { status ->
            when (status) {
                ListenerStatus.NO_PERMISSION -> accessRequest.request()
                ListenerStatus.DISCONNECTED -> viewModel.reconnect()
                ListenerStatus.ACTIVE -> Unit
            }
        },
        onFixBattery = { BatteryOptimization.request(context) },
        onTestAnnouncement = viewModel::testAnnouncement,
    )
}

@Composable
private fun BatteryWarningCard(onFix: () -> Unit) {
    Card(
        onClick = onFix,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                Icons.Filled.BatteryAlert,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSecondaryContainer,
            )
            Spacer(Modifier.width(12.dp))
            Text(
                text = stringResource(R.string.dashboard_battery_warning),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun DashboardContent(
    state: DashboardUiState,
    onFixListener: (ListenerStatus) -> Unit,
    onFixBattery: () -> Unit,
    onTestAnnouncement: () -> Unit,
) {
    KuralScreenScaffold(
        title = stringResource(R.string.app_name),
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = onTestAnnouncement,
                icon = { Icon(Icons.Filled.RecordVoiceOver, contentDescription = null) },
                text = { Text(stringResource(R.string.action_test_announcement)) },
            )
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            state.health?.let { health ->
                item { ListenerHealthCard(health = health, onFix = { onFixListener(health.status) }) }
            }
            if (state.voiceStatus is VoiceStatus.Fallback || state.voiceStatus is VoiceStatus.Unavailable) {
                item { VoiceStatusBanner(state.voiceStatus) }
            }
            if (!state.batteryUnrestricted) {
                item { BatteryWarningCard(onFix = onFixBattery) }
            }
            item { TodayTotalCard(state.summary) }
            if (state.week.isNotEmpty()) {
                item { WeeklyChart(state.week) }
            }
            item {
                Text(
                    text = stringResource(R.string.dashboard_recent),
                    style = MaterialTheme.typography.titleMedium,
                )
            }
            if (state.todayPayments.isEmpty()) {
                item {
                    EmptyState(
                        icon = Icons.AutoMirrored.Filled.ReceiptLong,
                        title = stringResource(R.string.dashboard_empty_title),
                        message = stringResource(R.string.dashboard_empty_body),
                    )
                }
            } else {
                items(state.todayPayments, key = { it.id }) { payment ->
                    PaymentRow(payment)
                }
                // Keep the last row clear of the floating "Test voice" button.
                item { Spacer(Modifier.height(72.dp)) }
            }
        }
    }
}

@Composable
private fun TodayTotalCard(summary: TodaySummary) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
        ) {
            Text(
                text = stringResource(R.string.dashboard_today_total),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = formatRupees(summary.total),
                style = MaterialTheme.typography.displayMedium,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
            )
            Text(
                text = pluralStringResource(R.plurals.dashboard_payment_count, summary.count, summary.count),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
            )
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun DashboardPreview() {
    KuralPayTheme(dynamicColor = false) {
        DashboardContent(
            state = DashboardUiState(health = ListenerHealth(ListenerStatus.NO_PERMISSION)),
            onFixListener = {},
            onFixBattery = {},
            onTestAnnouncement = {},
        )
    }
}
