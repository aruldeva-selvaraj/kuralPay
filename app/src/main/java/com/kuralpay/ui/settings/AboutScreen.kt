package com.kuralpay.ui.settings

import androidx.annotation.StringRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Sms
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.kuralpay.BuildConfig
import com.kuralpay.R
import com.kuralpay.ui.components.KuralScreenScaffold
import com.kuralpay.ui.theme.KuralPayTheme

/** One feature in the About list. */
private data class Feature(
    val icon: ImageVector,
    @StringRes val title: Int,
    @StringRes val body: Int,
)

/** Point-by-point feature list. Bank SMS only exists in the sideloaded "full" build. */
private val features: List<Feature> = buildList {
    add(Feature(Icons.Filled.RecordVoiceOver, R.string.about_f_voice_title, R.string.about_f_voice_body))
    add(Feature(Icons.Filled.Apps, R.string.about_f_apps_title, R.string.about_f_apps_body))
    add(Feature(Icons.Filled.ContentCopy, R.string.about_f_dedup_title, R.string.about_f_dedup_body))
    add(Feature(Icons.Filled.BarChart, R.string.about_f_dashboard_title, R.string.about_f_dashboard_body))
    add(Feature(Icons.AutoMirrored.Filled.ReceiptLong, R.string.about_f_history_title, R.string.about_f_history_body))
    add(Feature(Icons.Filled.Tune, R.string.about_f_control_title, R.string.about_f_control_body))
    add(Feature(Icons.Filled.BatteryChargingFull, R.string.about_f_reliable_title, R.string.about_f_reliable_body))
    if (BuildConfig.SMS_SUPPORTED) {
        add(Feature(Icons.Filled.Sms, R.string.about_f_sms_title, R.string.about_f_sms_body))
    }
    add(Feature(Icons.Filled.Lock, R.string.about_f_private_title, R.string.about_f_private_body))
}

private val howItWorks = listOf(R.string.about_step_1, R.string.about_step_2, R.string.about_step_3)

@Composable
fun AboutScreen(onBack: () -> Unit) {
    KuralScreenScaffold(title = stringResource(R.string.settings_section_about), onBack = onBack) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            AboutHeader()

            SectionTitle(stringResource(R.string.about_how_title))
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    howItWorks.forEachIndexed { index, step -> NumberedStep(index + 1, stringResource(step)) }
                }
            }

            SectionTitle(stringResource(R.string.about_features_title))
            features.forEachIndexed { index, feature ->
                FeatureRow(number = index + 1, feature = feature)
            }

            HorizontalDivider()
            Text(
                text = stringResource(R.string.about_disclaimer),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = stringResource(R.string.about_version, BuildConfig.VERSION_NAME),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
private fun AboutHeader() {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // Rebuilt from the adaptive icon's layers (painterResource can't load adaptive-icon XML).
        Box(
            modifier = Modifier
                .size(96.dp)
                .clip(CircleShape)
                .background(Brush.linearGradient(listOf(Color(0xFF12936A), Color(0xFF07553D)))),
        ) {
            Image(
                painter = painterResource(R.drawable.ic_launcher_foreground),
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
            )
        }
        Spacer(Modifier.height(12.dp))
        Text(
            text = stringResource(R.string.app_name),
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
        )
        Text(
            text = stringResource(R.string.about_tagline),
            style = MaterialTheme.typography.bodyLarge,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = stringResource(R.string.about_name_meaning),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(text = text, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
}

@Composable
private fun NumberedStep(number: Int, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Surface(shape = CircleShape, color = MaterialTheme.colorScheme.primary, modifier = Modifier.size(28.dp)) {
            Box(contentAlignment = Alignment.Center) {
                Text(
                    text = number.toString(),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onPrimary,
                )
            }
        }
        Spacer(Modifier.width(12.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onPrimaryContainer,
        )
    }
}

@Composable
private fun FeatureRow(number: Int, feature: Feature) {
    Row(verticalAlignment = Alignment.Top) {
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.secondaryContainer,
            modifier = Modifier.size(40.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = feature.icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                )
            }
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "$number. ${stringResource(feature.title)}",
                style = MaterialTheme.typography.titleSmall,
            )
            Text(
                text = stringResource(feature.body),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Preview(showBackground = true, heightDp = 1400)
@Composable
private fun AboutPreview() {
    KuralPayTheme(dynamicColor = false) { AboutScreen(onBack = {}) }
}
