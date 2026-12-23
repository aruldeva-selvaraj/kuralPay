package com.kuralpay.ui.components

import android.text.format.DateUtils
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.kuralpay.R
import com.kuralpay.domain.Payment
import com.kuralpay.domain.SourceApp
import com.kuralpay.domain.SourceType
import com.kuralpay.ui.theme.KuralPayTheme
import java.math.BigDecimal

/** One payment in a list: app icon, sender, app · time, amount. */
@Composable
fun PaymentRow(
    payment: Payment,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val sender = payment.displaySender ?: stringResource(R.string.payment_unknown_sender)
    val time = DateUtils.formatDateTime(context, payment.timestamp, DateUtils.FORMAT_SHOW_TIME)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PaymentAvatar(payment)
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = sender,
                style = MaterialTheme.typography.bodyLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = "${payment.sourceApp.displayName} · $time",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(Modifier.width(8.dp))
        Text(
            text = "+" + formatRupees(payment.amount),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.primary,
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun PaymentRowPreview() {
    KuralPayTheme(dynamicColor = false) {
        PaymentRow(
            Payment(
                amount = BigDecimal("1250.50"),
                senderName = "Ramesh Kumar",
                senderVpa = null,
                utr = null,
                sourceApp = SourceApp.GPAY,
                sourceType = SourceType.NOTIFICATION,
                rawText = "",
                timestamp = 0L,
            ),
        )
    }
}
