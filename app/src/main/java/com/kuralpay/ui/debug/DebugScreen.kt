package com.kuralpay.ui.debug

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Inbox
import androidx.compose.material3.Card
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
import com.kuralpay.core.parser.PaymentParser
import com.kuralpay.domain.SourceApp
import com.kuralpay.ui.components.EmptyState
import com.kuralpay.ui.components.KuralScreenScaffold
import com.kuralpay.ui.components.ListenerHealthCard
import com.kuralpay.ui.components.formatDateTime

/**
 * Debug tools (debug builds only): listener status, raw sample recording,
 * test notifications, parser tester, and JSON export. Each recorded sample shows
 * what the current rules make of it. Phase 5 adds the payment simulator.
 */
@Composable
fun DebugScreen(viewModel: DebugViewModel = hiltViewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val testerInput by viewModel.testerInput.collectAsStateWithLifecycle()
    val testerResult by viewModel.testerResult.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val accessRequest = rememberNotificationAccessRequest()

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { viewModel.refresh() }

    LaunchedEffect(Unit) {
        viewModel.messages.collect { message ->
            val text = if (message.arg != null) {
                context.getString(message.resId, message.arg)
            } else {
                context.getString(message.resId)
            }
            snackbarHostState.showSnackbar(text)
        }
    }

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json"),
    ) { uri -> uri?.let(viewModel::export) }

    // Android 13+ needs runtime permission to post the test notification.
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { viewModel.sendTestNotification() }

    val onSendTest = {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            viewModel.sendTestNotification()
        }
    }

    KuralScreenScaffold(
        title = stringResource(R.string.debug_title),
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            state.health?.let { health ->
                item {
                    ListenerHealthCard(
                        health = health,
                        onFix = {
                            when (health.status) {
                                ListenerStatus.NO_PERMISSION -> accessRequest.request()
                                ListenerStatus.DISCONNECTED -> viewModel.reconnect()
                                ListenerStatus.ACTIVE -> Unit
                            }
                        },
                    )
                }
                health.lastEventAt?.let { lastEvent ->
                    item {
                        Text(
                            text = stringResource(R.string.debug_last_event, formatDateTime(context, lastEvent)),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            item {
                Card {
                    ListItem(
                        headlineContent = { Text(stringResource(R.string.debug_recording_title)) },
                        supportingContent = { Text(stringResource(R.string.debug_recording_desc)) },
                        trailingContent = {
                            Switch(checked = state.recording, onCheckedChange = viewModel::setRecording)
                        },
                    )
                }
            }

            item {
                FilledTonalButton(onClick = onSendTest, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.debug_send_test))
                }
            }
            item {
                OutlinedButton(onClick = viewModel::simulateSms, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.debug_simulate_sms))
                }
            }

            item {
                ParserTesterCard(
                    input = testerInput,
                    result = testerResult,
                    onTextChange = viewModel::onTesterTextChange,
                    onPackageChange = viewModel::onTesterPackageChange,
                )
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.debug_samples_header, state.sampleCount),
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(onClick = viewModel::clearSamples, enabled = state.sampleCount > 0) {
                        Text(stringResource(R.string.debug_clear))
                    }
                    OutlinedButton(
                        onClick = { exportLauncher.launch("kural-raw-samples-${System.currentTimeMillis()}.json") },
                        enabled = state.sampleCount > 0,
                    ) {
                        Text(stringResource(R.string.debug_export))
                    }
                }
            }

            if (state.samples.isEmpty()) {
                item {
                    EmptyState(
                        icon = Icons.Filled.Inbox,
                        title = stringResource(R.string.debug_no_samples_title),
                        message = stringResource(R.string.debug_no_samples_body),
                    )
                }
            } else {
                items(state.samples, key = { it.sample.id }) { sampleUi -> RawSampleCard(sampleUi) }
            }
        }
    }
}

@Composable
private fun RawSampleCard(sampleUi: SampleUi) {
    val sample = sampleUi.sample
    val context = LocalContext.current
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            val source = if (sample.packageName == PaymentParser.SMS_KEY) {
                SourceApp.BANK_SMS
            } else {
                SourceApp.fromPackage(sample.packageName)
            }
            Text(
                text = "${source.displayName} · " + formatDateTime(context, sample.postedAt),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
            )
            Text(
                text = listOfNotNull(sample.packageName, sample.channelId, sample.category).joinToString(" · "),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            SelectionContainer {
                Text(text = sample.text, style = MaterialTheme.typography.bodyMedium)
            }
            ParseResultView(sampleUi.result)
        }
    }
}
