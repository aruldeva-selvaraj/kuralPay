package com.kuralpay.ui.settings

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kuralpay.R
import com.kuralpay.ui.components.KuralScreenScaffold

/**
 * Bank-SMS backup ("full" flavor only). Shows a prominent disclosure before the runtime
 * permission request, and turns the feature off if the permission is later revoked.
 */
@Composable
fun SmsSettingsScreen(
    onBack: () -> Unit,
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var showDisclosure by remember { mutableStateOf(false) }
    var permissionDenied by remember { mutableStateOf(false) }

    fun hasPermission() = ContextCompat.checkSelfPermission(context, Manifest.permission.RECEIVE_SMS) ==
        PackageManager.PERMISSION_GRANTED

    // If the user revoked SMS permission in system settings, reflect that here.
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        if (settings?.smsBackupEnabled == true && !hasPermission()) viewModel.setSmsBackup(false)
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        permissionDenied = !granted
        if (granted) viewModel.setSmsBackup(true)
    }

    KuralScreenScaffold(title = stringResource(R.string.settings_section_sms), onBack = onBack) { padding ->
        val s = settings ?: return@KuralScreenScaffold
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState()),
        ) {
            SwitchRow(
                title = stringResource(R.string.sms_enable),
                description = stringResource(R.string.sms_enable_desc),
                checked = s.smsBackupEnabled,
                onCheckedChange = { enable ->
                    when {
                        !enable -> viewModel.setSmsBackup(false)
                        hasPermission() -> viewModel.setSmsBackup(true)
                        else -> showDisclosure = true
                    }
                },
            )
            if (permissionDenied) {
                Text(
                    text = stringResource(R.string.sms_permission_denied),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(horizontal = 16.dp),
                )
            }
            HorizontalDivider(modifier = Modifier.padding(top = 8.dp))
            Text(
                text = stringResource(R.string.sms_how_it_works),
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(16.dp),
            )
        }
    }

    if (showDisclosure) {
        AlertDialog(
            onDismissRequest = { showDisclosure = false },
            title = { Text(stringResource(R.string.sms_disclosure_title)) },
            text = { Text(stringResource(R.string.sms_disclosure_text)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDisclosure = false
                        permissionLauncher.launch(Manifest.permission.RECEIVE_SMS)
                    },
                ) { Text(stringResource(R.string.action_continue)) }
            },
            dismissButton = {
                TextButton(onClick = { showDisclosure = false }) { Text(stringResource(R.string.action_cancel)) }
            },
        )
    }
}
