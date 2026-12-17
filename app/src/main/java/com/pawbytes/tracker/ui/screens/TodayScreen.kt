package com.pawbytes.tracker.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.pawbytes.tracker.R
import com.pawbytes.tracker.data.DataSource
import com.pawbytes.tracker.data.DaySummary
import com.pawbytes.tracker.data.HourUsage
import com.pawbytes.tracker.ui.UiState
import com.pawbytes.tracker.ui.components.BarEntry
import com.pawbytes.tracker.ui.components.FurCard
import com.pawbytes.tracker.ui.components.LegendRow
import com.pawbytes.tracker.ui.components.MascotBubble
import com.pawbytes.tracker.ui.components.PermissionsCard
import com.pawbytes.tracker.ui.components.ScreenHeader
import com.pawbytes.tracker.ui.components.PlanCard
import com.pawbytes.tracker.ui.components.StackedBarChart
import com.pawbytes.tracker.ui.components.UsageHero
import com.pawbytes.tracker.ui.components.rememberLiveSpeed
import com.pawbytes.tracker.util.Dates
import com.pawbytes.tracker.util.Furry
import com.pawbytes.tracker.util.SizeFormatter
import java.time.LocalDate
import java.time.LocalTime

@Composable
fun TodayScreen(
    state: UiState,
    onSelectDate: (LocalDate) -> Unit,
    onRefresh: () -> Unit,
    onPermissionsChanged: () -> Unit,
) {
    val fmt = remember(state.settings) { state.settings.formatter }
    val today = LocalDate.now()
    val isToday = state.selectedDate == today
    val day = state.day

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            ScreenHeader(
                title = if (isToday) "Sniff Report" else "Past Sniffs",
                subtitle = Dates.dayTitle(state.selectedDate, today),
                trailing = {
                    Row {
                        IconButton(onClick = { onSelectDate(state.selectedDate.minusDays(1)) }) {
                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, "Previous day")
                        }
                        IconButton(onClick = { onSelectDate(state.selectedDate.plusDays(1)) }, enabled = !isToday) {
                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, "Next day")
                        }
                        if (isToday) {
                            IconButton(onClick = onRefresh) { Icon(Icons.Filled.Refresh, "Sniff now") }
                        }
                    }
                },
            )
        }

        item {
            UsageHero(
                wifi = day?.wifi,
                mobile = day?.mobile,
                caption = if (isToday) "today" else "that day",
                yesterday = if (isToday) state.yesterday else null,
                fmt = fmt,
            )
        }

        item {
            val text = if (day == null) {
                "*sniff sniff* Fetching your numbers..."
            } else if (isToday) {
                val hour = LocalTime.now().hour
                Furry.greeting(state.settings.mascot, state.settings.name, day.wifi, day.mobile, hour, fmt, seed = hour)
            } else {
                "*sniffs the trail* On ${Dates.dayTitle(state.selectedDate, today)} you used " +
                    "${fmt.format(day.wifi.total)} on Wi-Fi and ${fmt.format(day.mobile.total)} on mobile."
            }
            MascotBubble(state.settings.mascot, text)
        }

        val plan = state.plan
        if (isToday && plan != null) {
            item { PlanCard(plan, fmt, state.settings.name) }
        }

        if (day != null) {
            item { HourlyCard(day, isToday, fmt, state.settings.unitBase) }
            item { HourTable(day, fmt) }
        }

        if (isToday) {
            item { ConnectionCard(state, fmt) }
        }

        item { SourceNote(state.source, state.perms.usageAccess) }

        if (isToday && (!state.perms.usageAccess || !state.perms.canNameWifiInBackground)) {
            item {
                PermissionsCard(
                    perms = state.perms,
                    mascotName = state.settings.name,
                    onChanged = onPermissionsChanged,
                    showGranted = false,
                )
            }
        }
        item { Spacer(Modifier.height(8.dp)) }
    }
}

@Composable
private fun HourlyCard(day: DaySummary, isToday: Boolean, fmt: SizeFormatter, unitBase: Int) {
    val now = System.currentTimeMillis()
    val currentIndex = day.hours.indexOfLast { it.hourStart <= now }.takeIf { isToday && it >= 0 }
    val busiest = day.hours.indices.maxByOrNull { day.hours[it].wifi.total + day.hours[it].mobile.total }
    var selected by rememberSaveable(day.dayStart) { mutableStateOf(currentIndex ?: busiest) }
    val wifiColor = MaterialTheme.colorScheme.primary
    val mobileColor = MaterialTheme.colorScheme.secondary

    FurCard(title = "Hour by hour", icon = painterResource(R.drawable.ic_paw)) {
        val sel = selected?.let { day.hours.getOrNull(it) }
        if (sel != null) {
            Text(
                Dates.hourRange(sel.hourOfDay) + if (sel.hourStart <= now && sel.hourStart + 3_600_000 > now) "  (now)" else "",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(verticalAlignment = Alignment.Bottom) {
                Text(fmt.format(sel.wifi.total), style = MaterialTheme.typography.titleLarge, color = wifiColor)
                Text(" Wi-Fi   ", style = MaterialTheme.typography.bodySmall)
                Text(fmt.format(sel.mobile.total), style = MaterialTheme.typography.titleLarge, color = mobileColor)
                Text(" mobile", style = MaterialTheme.typography.bodySmall)
            }
            Spacer(Modifier.height(8.dp))
        }
        StackedBarChart(
            entries = day.hours.map {
                BarEntry(label = "${it.hourOfDay}h", wifi = it.wifi.total, mobile = it.mobile.total, future = it.hourStart > now)
            },
            selected = selected,
            onSelect = { selected = it },
            fmt = fmt,
            unitBase = unitBase,
            labelEvery = 6,
        )
        Spacer(Modifier.height(8.dp))
        LegendRow(listOf("Wi-Fi" to wifiColor, "Mobile" to mobileColor))
    }
}

@Composable
private fun HourTable(day: DaySummary, fmt: SizeFormatter) {
    var showAll by rememberSaveable(day.dayStart) { mutableStateOf(false) }
    val used = day.hours.filter { it.wifi.total + it.mobile.total > 0 }.reversed()
    val rows: List<HourUsage> = if (showAll) used else used.take(6)
    FurCard(
        title = "Sniff log",
        icon = painterResource(R.drawable.ic_wifi),
        trailing = {
            if (used.size > 6) {
                TextButton(onClick = { showAll = !showAll }) { Text(if (showAll) "Less" else "All ${used.size} hours") }
            }
        },
    ) {
        if (used.isEmpty()) {
            Text("No bytes sniffed on this day yet.", style = MaterialTheme.typography.bodyMedium)
            return@FurCard
        }
        Row(Modifier.fillMaxWidth()) {
            Text("Hour", style = MaterialTheme.typography.labelMedium, modifier = Modifier.weight(1f))
            Text("Wi-Fi", style = MaterialTheme.typography.labelMedium, modifier = Modifier.weight(1f))
            Text("Mobile", style = MaterialTheme.typography.labelMedium, modifier = Modifier.weight(1f))
        }
        HorizontalDivider(Modifier.padding(vertical = 6.dp), color = MaterialTheme.colorScheme.outlineVariant)
        rows.forEach { h ->
            Row(Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
                Text(Dates.hourLabel(h.hourOfDay), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                Text(
                    fmt.format(h.wifi.total),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    fmt.format(h.mobile.total),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

/** Where the phone is connected right now, plus live download / upload speed. */
@Composable
private fun ConnectionCard(state: UiState, fmt: SizeFormatter) {
    val net = state.net
    val wifiName = state.wifiName ?: net?.wifi?.name
    val (icon, text) = when {
        net == null -> R.drawable.ic_paw to "Sniffing the air..."
        net.wifi != null && !net.wifiNameKnown ->
            R.drawable.ic_wifi to "On a Wi-Fi network whose name Android is hiding (allow location access to see it)"
        net.wifi != null -> R.drawable.ic_wifi to "Curled up on Wi-Fi \"$wifiName\""
        net.onMobile -> R.drawable.ic_cell to "Roaming on mobile data${net.carrier?.let { " (${it.name})" } ?: ""}"
        else -> R.drawable.ic_paw to "No connection right now. Napping~"
    }
    val speed by rememberLiveSpeed()
    val busy = speed.rx + speed.tx >= 1_000_000
    FurCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(painterResource(icon), null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(10.dp))
            Text(text, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        }
        Spacer(Modifier.height(10.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("↓ ${fmt.speed(speed.rx)}", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.width(16.dp))
            Text("↑ ${fmt.speed(speed.tx)}", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.tertiary)
            Spacer(Modifier.weight(1f))
            Text(
                if (busy) "${state.settings.mascot.emoji} *zoomies!*" else "live",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
fun SourceNote(source: DataSource, hasUsageAccess: Boolean) {
    val text = when {
        source == DataSource.SYSTEM -> "Totals come from Android's own data counters. Per-network numbers come from PawBytes' sniffer."
        hasUsageAccess -> "Totals come from PawBytes' sniffer (you chose sniffer-only in Settings)."
        else -> "Totals come from PawBytes' sniffer, which only counts while it's installed. Grant Usage access for exact numbers."
    }
    Text(
        text,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = 6.dp),
    )
}
