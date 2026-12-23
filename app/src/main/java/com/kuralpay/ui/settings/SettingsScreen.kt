package com.kuralpay.ui.settings

import androidx.annotation.StringRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.FilterAlt
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.PrivacyTip
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Sms
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import com.kuralpay.BuildConfig
import com.kuralpay.R
import com.kuralpay.core.billing.AccessRepository
import com.kuralpay.ui.components.KuralScreenScaffold
import com.kuralpay.ui.theme.KuralPayTheme

/** Top-level settings sections. SMS is listed only in the "full" flavor. */
enum class SettingsSection(
    @StringRes val titleRes: Int,
    @StringRes val descriptionRes: Int,
    val icon: ImageVector,
) {
    PRO(R.string.settings_section_pro, R.string.settings_section_pro_desc, Icons.Filled.WorkspacePremium),
    VOICE(R.string.settings_section_voice, R.string.settings_section_voice_desc, Icons.Filled.RecordVoiceOver),
    FILTERS(R.string.settings_section_filters, R.string.settings_section_filters_desc, Icons.Filled.FilterAlt),
    APPS(R.string.settings_section_apps, R.string.settings_section_apps_desc, Icons.Filled.Apps),
    RELIABILITY(
        R.string.settings_section_reliability,
        R.string.settings_section_reliability_desc,
        Icons.Filled.BatteryChargingFull,
    ),
    SMS(R.string.settings_section_sms, R.string.settings_section_sms_desc, Icons.Filled.Sms),
    PRIVACY(R.string.settings_section_privacy, R.string.settings_section_privacy_desc, Icons.Filled.PrivacyTip),
    ABOUT(R.string.settings_section_about, R.string.settings_section_about_desc, Icons.Filled.Info),
    ;

    companion object {
        val visible: List<SettingsSection> = entries.filter {
            (it != SMS || BuildConfig.SMS_SUPPORTED) && (it != PRO || AccessRepository.paywallEnabled)
        }
    }
}

@Composable
fun SettingsScreen(onOpen: (SettingsSection) -> Unit) {
    KuralScreenScaffold(title = stringResource(R.string.nav_settings)) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            items(SettingsSection.visible) { section ->
                ListItem(
                    headlineContent = { Text(stringResource(section.titleRes)) },
                    supportingContent = { Text(stringResource(section.descriptionRes)) },
                    leadingContent = { Icon(section.icon, contentDescription = null) },
                    trailingContent = {
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null)
                    },
                    modifier = Modifier.clickable { onOpen(section) },
                )
                HorizontalDivider()
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun SettingsPreview() {
    KuralPayTheme(dynamicColor = false) { SettingsScreen(onOpen = {}) }
}
