package com.kuralpay.ui.components

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.kuralpay.R
import com.kuralpay.core.oem.OemAutostart
import com.kuralpay.core.oem.OemBrand

/** Step-by-step autostart instructions for this phone's maker, with a shortcut to the right screen. */
@Composable
fun AutostartGuideDialog(
    brand: OemBrand,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.autostart_dialog_title, OemAutostart.deviceMakerName())) },
        text = { Text(stringResource(brand.stepsRes)) },
        confirmButton = {
            TextButton(
                onClick = {
                    OemAutostart.open(context, brand)
                    onDismiss()
                },
            ) { Text(stringResource(R.string.autostart_open)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
        },
    )
}
