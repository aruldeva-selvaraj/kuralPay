package com.kuralpay.ui.dashboard

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import android.text.format.DateUtils
import com.kuralpay.R
import com.kuralpay.domain.DayTotal
import com.kuralpay.ui.components.formatRupees
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Last-7-days bar chart. Single series: one hue, no legend (the title names it).
 * The selected day (default: today) is full strength with a direct value label;
 * other days are a lighter step of the same hue. Each day's whole column is the tap target.
 */
@Composable
fun WeeklyChart(days: List<DayTotal>, modifier: Modifier = Modifier) {
    if (days.isEmpty()) return
    val context = LocalContext.current
    var selected by remember(days.size) { mutableIntStateOf(days.lastIndex) }
    val selectedIndex = selected.coerceIn(0, days.lastIndex)

    val weekday = remember { SimpleDateFormat("EEE", Locale.getDefault()) }
    val maxPaise = days.maxOf { it.total.movePointRight(2).toLong() }.coerceAtLeast(1)

    val barColor = MaterialTheme.colorScheme.primary
    val mutedBarColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
    val baselineColor = MaterialTheme.colorScheme.outlineVariant

    val summary = days.joinToString(", ") { "${weekday.format(Date(it.dayStart))} ${formatRupees(it.total)}" }
    val chartDescription = stringResource(R.string.dashboard_chart_cd, summary)

    Card(modifier = modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(stringResource(R.string.dashboard_last_7_days), style = MaterialTheme.typography.titleMedium)
            val sel = days[selectedIndex]
            Text(
                text = stringResource(
                    R.string.dashboard_chart_selected,
                    DateUtils.formatDateTime(
                        context,
                        sel.dayStart,
                        DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_SHOW_WEEKDAY or DateUtils.FORMAT_ABBREV_ALL,
                    ),
                    formatRupees(sel.total),
                ),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(120.dp)
                    .padding(top = 12.dp)
                    .semantics { contentDescription = chartDescription }
                    .pointerInput(days.size) {
                        detectTapGestures { offset ->
                            val slot = size.width / days.size
                            selected = (offset.x / slot).toInt().coerceIn(0, days.lastIndex)
                        }
                    },
            ) {
                val slot = size.width / days.size
                val barWidth = (slot * 0.5f).coerceAtMost(28.dp.toPx())
                val radius = 4.dp.toPx()
                val baselineY = size.height - 1.dp.toPx()

                days.forEachIndexed { i, day ->
                    val paise = day.total.movePointRight(2).toLong()
                    if (paise <= 0) return@forEachIndexed
                    val h = (paise.toFloat() / maxPaise) * baselineY
                    val left = i * slot + (slot - barWidth) / 2
                    val top = baselineY - h.coerceAtLeast(radius)
                    // Rounded data end, square base anchored to the baseline.
                    val path = Path().apply {
                        addRoundRect(
                            RoundRect(
                                left = left,
                                top = top,
                                right = left + barWidth,
                                bottom = baselineY,
                                topLeftCornerRadius = CornerRadius(radius),
                                topRightCornerRadius = CornerRadius(radius),
                                bottomLeftCornerRadius = CornerRadius.Zero,
                                bottomRightCornerRadius = CornerRadius.Zero,
                            ),
                        )
                    }
                    drawPath(path, color = if (i == selectedIndex) barColor else mutedBarColor)
                }
                drawLine(
                    color = baselineColor,
                    start = Offset(0f, baselineY),
                    end = Offset(size.width, baselineY),
                    strokeWidth = 1.dp.toPx(),
                )
            }

            Row(modifier = Modifier.fillMaxWidth()) {
                days.forEachIndexed { i, day ->
                    Text(
                        text = weekday.format(Date(day.dayStart)),
                        style = MaterialTheme.typography.labelSmall,
                        color = if (i == selectedIndex) {
                            MaterialTheme.colorScheme.onSurface
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}
