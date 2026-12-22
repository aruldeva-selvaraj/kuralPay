package com.kuralpay.ui.components

import android.text.format.DateUtils
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.kuralpay.R
import com.kuralpay.core.listener.ListenerHealth
import com.kuralpay.core.listener.ListenerStatus
import com.kuralpay.ui.theme.HealthColors

/**
 * Shows whether Kural Pay is actually listening. Tappable when there's something to fix:
 * NO_PERMISSION opens notification access settings, DISCONNECTED asks for a rebind.
 */
@Composable
fun ListenerHealthCard(
    health: ListenerHealth,
    onFix: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val (color, title, hint) = when (health.status) {
        ListenerStatus.ACTIVE -> Triple(
            HealthColors.Active,
            stringResource(R.string.health_active),
            health.lastConnectedAt?.let {
                stringResource(R.string.health_active_hint, formatDateTime(context, it))
            },
        )
        ListenerStatus.DISCONNECTED -> Triple(
            HealthColors.Warning,
            stringResource(R.string.health_disconnected),
            stringResource(R.string.health_disconnected_hint),
        )
        ListenerStatus.NO_PERMISSION -> Triple(
            HealthColors.Error,
            stringResource(R.string.health_no_permission),
            stringResource(R.string.health_no_permission_hint),
        )
    }
    val fixable = health.status != ListenerStatus.ACTIVE
    val colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)

    val content: @Composable () -> Unit = {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Surface(shape = CircleShape, color = color, modifier = Modifier.size(12.dp)) {}
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(text = title, style = MaterialTheme.typography.titleSmall)
                if (hint != null) {
                    Text(
                        text = hint,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            if (fixable) {
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null)
            }
        }
    }

    if (fixable) {
        Card(onClick = onFix, modifier = modifier, colors = colors) { content() }
    } else {
        Card(modifier = modifier, colors = colors) { content() }
    }
}

fun formatDateTime(context: android.content.Context, millis: Long): String =
    DateUtils.formatDateTime(
        context,
        millis,
        DateUtils.FORMAT_SHOW_TIME or DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_ABBREV_MONTH,
    )
