package com.kuralpay.ui.history

import android.text.format.DateUtils
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SearchOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DateRangePicker
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDateRangePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.paging.LoadState
import androidx.paging.compose.collectAsLazyPagingItems
import androidx.paging.compose.itemKey
import com.kuralpay.BuildConfig
import com.kuralpay.R
import com.kuralpay.core.time.DayBoundaries
import com.kuralpay.domain.SourceApp
import com.kuralpay.ui.components.EmptyState
import com.kuralpay.ui.components.KuralScreenScaffold
import com.kuralpay.ui.components.PaymentRow

/** App chips; Bank SMS only in the "full" flavor, which has the SMS source. */
private val filterApps = SourceApp.entries.filter { it != SourceApp.BANK_SMS || BuildConfig.SMS_SUPPORTED }

@Composable
fun HistoryScreen(viewModel: HistoryViewModel = hiltViewModel()) {
    val search by viewModel.search.collectAsStateWithLifecycle()
    val apps by viewModel.apps.collectAsStateWithLifecycle()
    val range by viewModel.range.collectAsStateWithLifecycle()
    val selected by viewModel.selected.collectAsStateWithLifecycle()
    val items = viewModel.items.collectAsLazyPagingItems()
    val context = LocalContext.current
    val snackbar = remember { SnackbarHostState() }
    var pickingDates by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        viewModel.messages.collect { msg ->
            val text = if (msg.arg != null) context.getString(msg.resId, msg.arg) else context.getString(msg.resId)
            snackbar.showSnackbar(text)
        }
    }

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/csv"),
    ) { uri -> uri?.let(viewModel::export) }

    KuralScreenScaffold(
        title = stringResource(R.string.nav_history),
        snackbarHost = { SnackbarHost(snackbar) },
        actions = {
            IconButton(onClick = { exportLauncher.launch("kural-pay-${System.currentTimeMillis()}.csv") }) {
                Icon(Icons.Filled.FileDownload, contentDescription = stringResource(R.string.history_export))
            }
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            OutlinedTextField(
                value = search,
                onValueChange = viewModel::onSearchChange,
                placeholder = { Text(stringResource(R.string.history_search)) },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                trailingIcon = {
                    if (search.isNotEmpty()) {
                        IconButton(onClick = { viewModel.onSearchChange("") }) {
                            Icon(Icons.Filled.Clear, contentDescription = stringResource(R.string.action_clear))
                        }
                    }
                },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
            )

            Row(
                modifier = Modifier
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                val dateLabel = range?.let {
                    DateUtils.formatDateRange(context, it.from, it.to, DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_ABBREV_MONTH)
                } ?: stringResource(R.string.history_all_dates)
                FilterChip(
                    selected = range != null,
                    onClick = { pickingDates = true },
                    label = { Text(dateLabel) },
                    leadingIcon = { Icon(Icons.Filled.DateRange, contentDescription = null) },
                    trailingIcon = if (range != null) {
                        {
                            Icon(
                                Icons.Filled.Close,
                                contentDescription = stringResource(R.string.action_clear),
                                modifier = Modifier.clickable { viewModel.clearDateRange() },
                            )
                        }
                    } else {
                        null
                    },
                )
                filterApps.forEach { app ->
                    FilterChip(
                        selected = app in apps,
                        onClick = { viewModel.toggleApp(app) },
                        label = {
                            Text(if (app == SourceApp.OTHER) stringResource(R.string.history_other_apps) else app.displayName)
                        },
                    )
                }
            }

            val filtered = search.isNotBlank() || apps.isNotEmpty() || range != null
            val refresh = items.loadState.refresh
            when {
                refresh is LoadState.Loading && items.itemCount == 0 -> Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) { CircularProgressIndicator() }

                refresh is LoadState.NotLoading && items.itemCount == 0 -> EmptyState(
                    icon = if (filtered) Icons.Filled.SearchOff else Icons.Filled.History,
                    title = stringResource(if (filtered) R.string.history_no_results else R.string.history_empty_title),
                    message = if (filtered) "" else stringResource(R.string.history_empty_body),
                )

                else -> {
                    val todayStart = remember { DayBoundaries.startOfDay(System.currentTimeMillis()) }
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    ) {
                        items(
                            count = items.itemCount,
                            key = items.itemKey {
                                when (it) {
                                    is HistoryItem.Header -> "h${it.dayStart}"
                                    is HistoryItem.Row -> "p${it.payment.id}"
                                }
                            },
                        ) { index ->
                            when (val item = items[index]) {
                                is HistoryItem.Header -> DayHeader(item.dayStart, todayStart)
                                is HistoryItem.Row -> PaymentRow(
                                    payment = item.payment,
                                    modifier = Modifier.clickable { viewModel.select(item.payment) },
                                )
                                null -> Unit
                            }
                        }
                    }
                }
            }
        }
    }

    if (pickingDates) {
        DateRangeDialog(
            onDismiss = { pickingDates = false },
            onConfirm = { start, end ->
                viewModel.setDateRange(start, end)
                pickingDates = false
            },
        )
    }

    selected?.let { payment ->
        PaymentDetailSheet(
            payment = payment,
            onReplay = { viewModel.replay(payment) },
            onDismiss = { viewModel.select(null) },
        )
    }
}

@Composable
private fun DayHeader(dayStart: Long, todayStart: Long) {
    val context = LocalContext.current
    val yesterdayStart = remember(todayStart) { DayBoundaries.lastDays(todayStart, 2).first() }
    val label = when (dayStart) {
        todayStart -> stringResource(R.string.history_today)
        yesterdayStart -> stringResource(R.string.history_yesterday)
        else -> DateUtils.formatDateTime(
            context,
            dayStart,
            DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_SHOW_WEEKDAY or DateUtils.FORMAT_ABBREV_ALL,
        )
    }
    Text(
        text = label,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(top = 16.dp, bottom = 4.dp),
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DateRangeDialog(
    onDismiss: () -> Unit,
    onConfirm: (startUtc: Long, endUtc: Long) -> Unit,
) {
    val state = rememberDateRangePickerState()
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(
                enabled = state.selectedStartDateMillis != null,
                onClick = {
                    state.selectedStartDateMillis?.let { start ->
                        onConfirm(start, state.selectedEndDateMillis ?: start)
                    }
                },
            ) { Text(stringResource(R.string.action_ok)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
        },
    ) {
        DateRangePicker(state = state, modifier = Modifier.weight(1f))
    }
}
