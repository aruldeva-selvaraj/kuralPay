package com.kuralpay.ui.pro

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kuralpay.R
import com.kuralpay.core.billing.AccessState
import com.kuralpay.core.billing.BillingManager
import com.kuralpay.core.billing.PurchaseEvent
import com.kuralpay.ui.components.KuralScreenScaffold

/** Kural Pay Pro: trial status, yearly subscription, promo code redemption. */
@Composable
fun ProScreen(
    onBack: () -> Unit,
    viewModel: ProViewModel = hiltViewModel(),
) {
    val access by viewModel.access.collectAsStateWithLifecycle()
    val offer by viewModel.offer.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbar = remember { SnackbarHostState() }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { viewModel.refresh() }

    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            snackbar.showSnackbar(
                context.getString(
                    when (event) {
                        PurchaseEvent.PURCHASED -> R.string.pro_event_purchased
                        PurchaseEvent.PENDING -> R.string.pro_event_pending
                        PurchaseEvent.FAILED -> R.string.pro_event_failed
                    },
                ),
            )
        }
    }

    KuralScreenScaffold(
        title = stringResource(R.string.pro_title),
        onBack = onBack,
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        val state = access ?: return@KuralScreenScaffold
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            StatusCard(state)

            Text(stringResource(R.string.pro_includes), style = MaterialTheme.typography.titleMedium)
            Feature(Icons.Filled.RecordVoiceOver, stringResource(R.string.pro_feature_voice))
            Feature(Icons.Filled.Bluetooth, stringResource(R.string.pro_feature_speaker))
            Feature(Icons.Filled.Search, stringResource(R.string.pro_feature_history))

            val canBuy = state is AccessState.Trial || state is AccessState.Expired || state is AccessState.Pending
            if (canBuy) {
                val price = offer?.formattedPrice
                Button(
                    onClick = {
                        val activity = context.findActivity()
                        if (activity == null || !viewModel.subscribe(activity)) viewModel.refresh()
                    },
                    enabled = price != null,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        if (price != null) {
                            stringResource(R.string.pro_subscribe, price)
                        } else {
                            stringResource(R.string.pro_price_loading)
                        },
                    )
                }
                Text(
                    text = if (price != null) {
                        stringResource(R.string.pro_terms, price)
                    } else {
                        stringResource(R.string.pro_price_unavailable)
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            if (state is AccessState.Pro && !state.lifetime) {
                OutlinedButton(
                    onClick = { BillingManager.openManageSubscription(context) },
                    modifier = Modifier.fillMaxWidth(),
                ) { Text(stringResource(R.string.pro_manage)) }
            }

            if (state !is AccessState.Pro && state !is AccessState.Unlimited) {
                TextButton(
                    onClick = { BillingManager.openRedeemCode(context) },
                    modifier = Modifier.fillMaxWidth(),
                ) { Text(stringResource(R.string.pro_redeem)) }
            }
        }
    }
}

@Composable
private fun StatusCard(state: AccessState) {
    val icon: ImageVector
    val title: String
    val body: String
    var warning = false
    when (state) {
        is AccessState.Trial -> {
            icon = Icons.Filled.HourglassTop
            title = pluralStringResource(R.plurals.pro_trial_days_left, state.daysLeft, state.daysLeft)
            body = stringResource(if (state.pending) R.string.pro_pending_body else R.string.pro_trial_body)
        }
        is AccessState.Pro -> {
            icon = Icons.Filled.WorkspacePremium
            title = stringResource(if (state.lifetime) R.string.pro_lifetime_title else R.string.pro_active_title)
            body = stringResource(if (state.lifetime) R.string.pro_lifetime_body else R.string.pro_active_body)
        }
        AccessState.Pending -> {
            icon = Icons.Filled.HourglassTop
            title = stringResource(R.string.pro_pending_title)
            body = stringResource(R.string.pro_pending_body)
        }
        AccessState.Expired -> {
            icon = Icons.Filled.Lock
            title = stringResource(R.string.pro_expired_title)
            body = stringResource(R.string.pro_expired_body)
            warning = true
        }
        AccessState.Unlimited -> {
            icon = Icons.Filled.CheckCircle
            title = stringResource(R.string.pro_unlimited_title)
            body = stringResource(R.string.pro_unlimited_body)
        }
    }
    val container = if (warning) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.primaryContainer
    val content = if (warning) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onPrimaryContainer
    Card(colors = CardDefaults.cardColors(containerColor = container, contentColor = content)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(32.dp))
            Spacer(Modifier.size(16.dp))
            Column {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Text(body, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

@Composable
private fun Feature(icon: ImageVector, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        Spacer(Modifier.size(12.dp))
        Text(text, style = MaterialTheme.typography.bodyLarge)
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
