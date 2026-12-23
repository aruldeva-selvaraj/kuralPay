package com.kuralpay.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.kuralpay.R
import com.kuralpay.core.listener.NotificationAccess

/**
 * "full" (sideloaded) flavor only. Android 13+ greys out the notification-access switch for
 * apps installed from a file; this tells the user how to allow it. The Play build has an
 * empty version: Play installs are never restricted, and it keeps these instructions out of
 * the Play APK.
 */
@Composable
fun RestrictedSettingsHint(onOpenAppInfo: () -> Unit) {
    val context = LocalContext.current
    val restricted = remember { NotificationAccess.mayBeRestricted(context) }
    if (!restricted) return
    Column {
        Spacer(Modifier.height(16.dp))
        Text(
            stringResource(R.string.access_restricted_hint),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.error,
        )
        TextButton(onClick = onOpenAppInfo) { Text(stringResource(R.string.action_open_app_info)) }
    }
}
