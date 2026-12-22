package com.kuralpay.ui.settings

import android.text.format.DateFormat
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kuralpay.R
import com.kuralpay.ui.components.KuralScreenScaffold
import java.util.Calendar

private const val MAX_MINIMUM_AMOUNT = 1_000_000

private enum class QuietEdge { START, END }

@Composable
fun FilterSettingsScreen(
    onBack: () -> Unit,
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    var editingEdge by remember { mutableStateOf<QuietEdge?>(null) }

    KuralScreenScaffold(title = stringResource(R.string.settings_section_filters), onBack = onBack) { padding ->
        val s = settings ?: return@KuralScreenScaffold
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState()),
        ) {
            SettingsHeader(stringResource(R.string.settings_min_amount))
            Text(
                text = stringResource(R.string.settings_min_amount_desc),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 16.dp),
            )
            var amountText by rememberSaveable { mutableStateOf(s.minimumAmount.toString()) }
            OutlinedTextField(
                value = amountText,
                onValueChange = { input ->
                    val digits = input.filter(Char::isDigit).take(7)
                    amountText = digits
                    viewModel.setMinimumAmount((digits.toIntOrNull() ?: 0).coerceAtMost(MAX_MINIMUM_AMOUNT))
                },
                label = { Text(stringResource(R.string.settings_min_amount_label)) },
                prefix = { Text("₹") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
            )

            HorizontalDivider()
            SwitchRow(
                title = stringResource(R.string.settings_quiet_hours),
                description = stringResource(R.string.settings_quiet_hours_desc),
                checked = s.quietHoursEnabled,
                onCheckedChange = { viewModel.setQuietHours(it, s.quietStartMinutes, s.quietEndMinutes) },
            )
            val context = LocalContext.current
            ListItem(
                headlineContent = { Text(stringResource(R.string.settings_quiet_start)) },
                trailingContent = { Text(formatMinutes(context, s.quietStartMinutes)) },
                modifier = Modifier.clickable(enabled = s.quietHoursEnabled) { editingEdge = QuietEdge.START },
            )
            ListItem(
                headlineContent = { Text(stringResource(R.string.settings_quiet_end)) },
                trailingContent = { Text(formatMinutes(context, s.quietEndMinutes)) },
                modifier = Modifier.clickable(enabled = s.quietHoursEnabled) { editingEdge = QuietEdge.END },
            )
        }

        editingEdge?.let { edge ->
            TimePickerDialog(
                initialMinutes = if (edge == QuietEdge.START) s.quietStartMinutes else s.quietEndMinutes,
                onDismiss = { editingEdge = null },
                onConfirm = { minutes ->
                    if (edge == QuietEdge.START) {
                        viewModel.setQuietHours(true, minutes, s.quietEndMinutes)
                    } else {
                        viewModel.setQuietHours(true, s.quietStartMinutes, minutes)
                    }
                    editingEdge = null
                },
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TimePickerDialog(
    initialMinutes: Int,
    onDismiss: () -> Unit,
    onConfirm: (Int) -> Unit,
) {
    val context = LocalContext.current
    val state = rememberTimePickerState(
        initialHour = initialMinutes / 60,
        initialMinute = initialMinutes % 60,
        is24Hour = DateFormat.is24HourFormat(context),
    )
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(onClick = { onConfirm(state.hour * 60 + state.minute) }) {
                Text(stringResource(R.string.action_ok))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
        },
        text = { TimePicker(state = state) },
    )
}

/** Minutes after midnight -> "10:00 PM" / "22:00" in the user's format. */
fun formatMinutes(context: android.content.Context, minutes: Int): String {
    val calendar = Calendar.getInstance().apply {
        set(Calendar.HOUR_OF_DAY, minutes / 60)
        set(Calendar.MINUTE, minutes % 60)
    }
    return DateFormat.getTimeFormat(context).format(calendar.time)
}
