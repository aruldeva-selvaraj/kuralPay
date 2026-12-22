package com.kuralpay.ui.settings

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.FilterAlt
import androidx.compose.material.icons.filled.PrivacyTip
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import com.kuralpay.R
import com.kuralpay.ui.components.KuralScreenScaffold
import com.kuralpay.ui.theme.KuralPayTheme

/** A top-level settings section. Each one opens its own detail screen in Phase 6. */
private enum class SettingsSection(
    @StringRes val titleRes: Int,
    @StringRes val descriptionRes: Int,
    val icon: ImageVector,
) {
    VOICE(R.string.settings_section_voice, R.string.settings_section_voice_desc, Icons.Filled.RecordVoiceOver),
    FILTERS(R.string.settings_section_filters, R.string.settings_section_filters_desc, Icons.Filled.FilterAlt),
    APPS(R.string.settings_section_apps, R.string.settings_section_apps_desc, Icons.Filled.Apps),
    RELIABILITY(
        R.string.settings_section_reliability,
        R.string.settings_section_reliability_desc,
        Icons.Filled.BatteryChargingFull,
    ),
    PRIVACY(R.string.settings_section_privacy, R.string.settings_section_privacy_desc, Icons.Filled.PrivacyTip),
}

@Composable
fun SettingsScreen() {
    KuralScreenScaffold(title = stringResource(R.string.nav_settings)) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            items(SettingsSection.entries) { section ->
                ListItem(
                    headlineContent = { Text(stringResource(section.titleRes)) },
                    supportingContent = { Text(stringResource(section.descriptionRes)) },
                    leadingContent = { Icon(section.icon, contentDescription = null) },
                    trailingContent = {
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null)
                    },
                )
                HorizontalDivider()
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun SettingsPreview() {
    KuralPayTheme(dynamicColor = false) { SettingsScreen() }
}
