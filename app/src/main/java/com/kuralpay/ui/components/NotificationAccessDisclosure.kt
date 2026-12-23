package com.kuralpay.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.kuralpay.R
import com.kuralpay.core.listener.NotificationAccess

/**
 * Google Play "prominent disclosure": what Kural Pay reads, why, and that it stays on the
 * phone, shown with an explicit "Agree" BEFORE the user is sent to the system
 * notification-access screen. Every entry point (onboarding, Dashboard, Settings) goes
 * through this; nothing calls [NotificationAccess.openSettings] directly from the release UI.
 */
@Composable
fun NotificationAccessDisclosureDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.access_disclosure_title)) },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                Text(stringResource(R.string.access_disclosure_text))
                // Sideloaded "full" build only (empty in the Play build): Android 13+ may grey
                // out the switch for apps installed from a file.
                RestrictedSettingsHint(
                    onOpenAppInfo = {
                        onDismiss()
                        NotificationAccess.openAppInfo(context)
                    },
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    onDismiss()
                    NotificationAccess.openSettings(context)
                },
            ) { Text(stringResource(R.string.action_agree_continue)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_not_now)) }
        },
    )
}

/**
 * Holds "is the disclosure showing" and renders it. Usage:
 * ```
 * val access = rememberNotificationAccessRequest()
 * Button(onClick = access::request) { … }
 * ```
 */
class NotificationAccessRequest internal constructor(private val showing: MutableState<Boolean>) {
    fun request() {
        showing.value = true
    }
}

@Composable
fun rememberNotificationAccessRequest(): NotificationAccessRequest {
    val showing = remember { mutableStateOf(false) }
    if (showing.value) NotificationAccessDisclosureDialog(onDismiss = { showing.value = false })
    return remember { NotificationAccessRequest(showing) }
}
