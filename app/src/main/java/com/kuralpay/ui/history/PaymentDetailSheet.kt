package com.kuralpay.ui.history

import android.text.format.DateUtils
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import com.kuralpay.R
import com.kuralpay.domain.Payment
import com.kuralpay.ui.components.formatRupees

/** Everything known about one payment, plus "Replay announcement". */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PaymentDetailSheet(
    payment: Payment,
    onReplay: () -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = "+" + formatRupees(payment.amount),
                style = MaterialTheme.typography.displaySmall,
                color = MaterialTheme.colorScheme.primary,
            )
            Text(
                text = payment.displaySender ?: stringResource(R.string.payment_unknown_sender),
                style = MaterialTheme.typography.titleLarge,
            )
            HorizontalDivider()

            DetailRow(stringResource(R.string.detail_upi_id), payment.senderVpa)
            DetailRow(stringResource(R.string.detail_utr), payment.utr)
            DetailRow(stringResource(R.string.detail_app), payment.sourceApp.displayName)
            DetailRow(
                stringResource(R.string.detail_time),
                DateUtils.formatDateTime(
                    context,
                    payment.timestamp,
                    DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_SHOW_TIME or DateUtils.FORMAT_SHOW_YEAR,
                ),
            )
            DetailRow(
                stringResource(R.string.detail_status),
                stringResource(if (payment.announced) R.string.detail_announced else R.string.detail_not_announced),
            )

            if (payment.rawText.isNotBlank()) {
                Text(
                    text = stringResource(R.string.detail_raw),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    SelectionContainer {
                        Text(
                            text = payment.rawText,
                            style = MaterialTheme.typography.bodySmall,
                            fontFamily = FontFamily.Monospace,
                            modifier = Modifier.padding(12.dp),
                        )
                    }
                }
            }

            Button(onClick = onReplay, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Filled.RecordVoiceOver, contentDescription = null)
                Spacer(Modifier.size(8.dp))
                Text(stringResource(R.string.action_replay))
            }
            Spacer(Modifier.size(16.dp))
        }
    }
}

@Composable
private fun DetailRow(label: String, value: String?) {
    Row(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(120.dp),
        )
        SelectionContainer {
            Text(text = value ?: "–", style = MaterialTheme.typography.bodyMedium)
        }
    }
}
