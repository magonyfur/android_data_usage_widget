package com.pawbytes.tracker.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.pawbytes.tracker.R
import com.pawbytes.tracker.data.DayUsage
import com.pawbytes.tracker.data.Traffic
import com.pawbytes.tracker.ui.UiState
import com.pawbytes.tracker.ui.components.BarEntry
import com.pawbytes.tracker.ui.components.FurCard
import com.pawbytes.tracker.ui.components.LegendRow
import com.pawbytes.tracker.ui.components.ScreenHeader
import com.pawbytes.tracker.ui.components.ShareBar
import com.pawbytes.tracker.ui.components.StackedBarChart
import com.pawbytes.tracker.util.Dates
import java.time.LocalDate

@Composable
fun HistoryScreen(state: UiState, onOpenDay: (LocalDate) -> Unit) {
    val fmt = remember(state.settings) { state.settings.formatter }
    var span by rememberSaveable { mutableIntStateOf(14) }
    val days = state.history.takeLast(span)
    var selected by rememberSaveable(span) { mutableStateOf<Int?>(null) }
    val wifiColor = MaterialTheme.colorScheme.primary
    val mobileColor = MaterialTheme.colorScheme.secondary
    val maxDay = days.maxOfOrNull { it.wifi.total + it.mobile.total }?.coerceAtLeast(1L) ?: 1L

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item { ScreenHeader("Paw Trail", "Your daily data footprints") }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(7, 14, 30).forEach { n ->
                    FilterChip(selected = span == n, onClick = { span = n }, label = { Text("$n days") })
                }
            }
        }

        item {
            val wifi = days.fold(Traffic.ZERO) { a, d -> a + d.wifi }
            val mobile = days.fold(Traffic.ZERO) { a, d -> a + d.mobile }
            // Average over the days that have data so far (oldest first), so a freshly installed
            // tracker doesn't divide one day of sniffing by the whole window.
            val firstActive = days.indexOfFirst { it.wifi.total + it.mobile.total > 0 }
            val avgDays = (if (firstActive < 0) days.size else days.size - firstActive).coerceAtLeast(1)
            FurCard(title = "Last $span days", icon = painterResource(R.drawable.ic_paw)) {
                Row(Modifier.fillMaxWidth()) {
                    Column(Modifier.weight(1f)) {
                        Text("Wi-Fi", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(fmt.format(wifi.total), style = MaterialTheme.typography.titleLarge, color = wifiColor)
                        Text("avg ${fmt.format(wifi.total / avgDays)}/day", style = MaterialTheme.typography.bodySmall)
                    }
                    Column(Modifier.weight(1f)) {
                        Text("Mobile", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(fmt.format(mobile.total), style = MaterialTheme.typography.titleLarge, color = mobileColor)
                        Text("avg ${fmt.format(mobile.total / avgDays)}/day", style = MaterialTheme.typography.bodySmall)
                    }
                }
                Spacer(Modifier.height(14.dp))
                val sel = selected?.let { days.getOrNull(it) }
                if (sel != null) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "${Dates.shortDay(sel.dayStart)}: ${fmt.format(sel.wifi.total)} Wi-Fi · ${fmt.format(sel.mobile.total)} mobile",
                            style = MaterialTheme.typography.labelLarge,
                            modifier = Modifier.weight(1f),
                        )
                        TextButton(onClick = { onOpenDay(Dates.localDate(sel.dayStart)) }) { Text("Hours") }
                    }
                } else {
                    Text("Tap a bar to see that day.", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Spacer(Modifier.height(6.dp))
                StackedBarChart(
                    entries = days.map {
                        BarEntry(Dates.localDate(it.dayStart).dayOfMonth.toString(), it.wifi.total, it.mobile.total)
                    },
                    selected = selected,
                    onSelect = { selected = it },
                    fmt = fmt,
                    unitBase = state.settings.unitBase,
                    labelEvery = when (span) {
                        7 -> 1
                        14 -> 2
                        else -> 5
                    },
                    labelFromEnd = true,
                )
                Spacer(Modifier.height(8.dp))
                LegendRow(listOf("Wi-Fi" to wifiColor, "Mobile" to mobileColor))
            }
        }

        items(days.reversed(), key = { it.dayStart }) { d ->
            DayRow(d, maxDay, fmt, onClick = { onOpenDay(Dates.localDate(d.dayStart)) })
        }
        item { SourceNote(state.source, state.perms.usageAccess) }
    }
}

@Composable
private fun DayRow(day: DayUsage, maxDay: Long, fmt: com.pawbytes.tracker.util.SizeFormatter, onClick: () -> Unit) {
    val total = day.wifi.total + day.mobile.total
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
    ) {
        Row(Modifier.padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(Dates.dayTitle(Dates.localDate(day.dayStart)).let { if (it.length > 16) Dates.shortDay(day.dayStart) else it }, style = MaterialTheme.typography.titleSmall)
                Spacer(Modifier.height(4.dp))
                ShareBar(total.toFloat() / maxDay, MaterialTheme.colorScheme.primary)
            }
            Column(Modifier.padding(start = 14.dp), horizontalAlignment = Alignment.End) {
                Text(fmt.format(day.wifi.total), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                Text(fmt.format(day.mobile.total), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.secondary)
            }
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
