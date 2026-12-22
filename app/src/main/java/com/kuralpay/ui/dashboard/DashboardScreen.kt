package com.kuralpay.ui.dashboard

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.kuralpay.R
import com.kuralpay.domain.TodaySummary
import com.kuralpay.ui.components.EmptyState
import com.kuralpay.ui.components.KuralScreenScaffold
import com.kuralpay.ui.components.formatRupees
import com.kuralpay.ui.theme.HealthColors
import com.kuralpay.ui.theme.KuralPayTheme

/**
 * Dashboard skeleton. Phase 1 shows static placeholders; the ViewModel with live
 * totals, the health badge and the 7-day chart arrive in Phases 4–7.
 */
@Composable
fun DashboardScreen() {
    DashboardContent(summary = TodaySummary(), onTestAnnouncement = { /* Phase 5 */ })
}

@Composable
private fun DashboardContent(
    summary: TodaySummary,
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
            item { HealthCard() }
            item { TodayTotalCard(summary) }
            item {
                Text(
                    text = stringResource(R.string.dashboard_recent),
                    style = MaterialTheme.typography.titleMedium,
                )
            }
            item {
                EmptyState(
                    icon = Icons.AutoMirrored.Filled.ReceiptLong,
                    title = stringResource(R.string.dashboard_empty_title),
                    message = stringResource(R.string.dashboard_empty_body),
                )
            }
        }
    }
}

@Composable
private fun HealthCard() {
    // Phase 7 replaces this with real ACTIVE / DISCONNECTED / NO_PERMISSION status.
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            StatusDot(color = HealthColors.Warning)
            Spacer(Modifier.width(12.dp))
            Column {
                Text(
                    text = stringResource(R.string.health_not_set_up),
                    style = MaterialTheme.typography.titleSmall,
                )
                Text(
                    text = stringResource(R.string.health_not_set_up_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun StatusDot(color: Color) {
    Surface(shape = CircleShape, color = color, modifier = Modifier.size(12.dp)) {}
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
        DashboardContent(summary = TodaySummary(), onTestAnnouncement = {})
    }
}
