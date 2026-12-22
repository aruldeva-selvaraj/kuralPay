package com.kuralpay.ui.debug

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.kuralpay.R
import com.kuralpay.core.parser.ParseResult
import com.kuralpay.core.parser.PaymentParser
import com.kuralpay.domain.SourceApp
import com.kuralpay.ui.components.formatRupees
import com.kuralpay.ui.theme.HealthColors

/** Paste any notification text, pick the app, and see what the parser makes of it. */
@Composable
fun ParserTesterCard(
    input: ParserTesterInput,
    result: ParseResult?,
    onTextChange: (String) -> Unit,
    onPackageChange: (String) -> Unit,
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(stringResource(R.string.debug_parser_title), style = MaterialTheme.typography.titleMedium)
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                val targets = SourceApp.entries.mapNotNull { app -> app.packageName?.let { it to app.displayName } } +
                    (PaymentParser.SMS_KEY to SourceApp.BANK_SMS.displayName)
                targets.forEach { (pkg, label) ->
                    FilterChip(
                        selected = input.packageName == pkg,
                        onClick = { onPackageChange(pkg) },
                        label = { Text(label) },
                    )
                }
            }
            OutlinedTextField(
                value = input.text,
                onValueChange = onTextChange,
                label = { Text(stringResource(R.string.debug_parser_input)) },
                minLines = 3,
                modifier = Modifier.fillMaxWidth(),
            )
            if (result != null) ParseResultView(result)
        }
    }
}

/** One-line summary of a parse result, plus details for credits. */
@Composable
fun ParseResultView(result: ParseResult) {
    when (result) {
        is ParseResult.Credit -> {
            val p = result.payment
            Column {
                Text(
                    text = stringResource(
                        R.string.debug_parse_credit,
                        formatRupees(p.amount),
                        p.senderName ?: stringResource(R.string.debug_unknown_sender),
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = HealthColors.Active,
                )
                Text(
                    text = stringResource(
                        R.string.debug_parse_details,
                        p.senderVpa ?: "–",
                        p.utr ?: "–",
                        p.ruleId,
                    ),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        is ParseResult.Rejected -> Text(
            text = stringResource(R.string.debug_parse_rejected, result.ruleId),
            style = MaterialTheme.typography.bodyMedium,
            color = HealthColors.Warning,
        )
        ParseResult.NoMatch -> Text(
            text = stringResource(R.string.debug_parse_no_match),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
