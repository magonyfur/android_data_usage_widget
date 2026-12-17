package com.pawbytes.tracker.ui.screens

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.pawbytes.tracker.R
import com.pawbytes.tracker.data.DayTraffic
import com.pawbytes.tracker.data.NetId
import com.pawbytes.tracker.data.NetType
import com.pawbytes.tracker.data.NetworkUsage
import com.pawbytes.tracker.data.UsageRange
import com.pawbytes.tracker.data.ref
import com.pawbytes.tracker.tracking.NetworkInspector
import com.pawbytes.tracker.ui.UiState
import com.pawbytes.tracker.ui.components.BarEntry
import com.pawbytes.tracker.ui.components.FurCard
import com.pawbytes.tracker.ui.components.ScreenHeader
import com.pawbytes.tracker.ui.components.ShareBar
import com.pawbytes.tracker.ui.components.StackedBarChart
import com.pawbytes.tracker.util.Dates
import com.pawbytes.tracker.util.Furry
import com.pawbytes.tracker.util.Permissions
import com.pawbytes.tracker.util.SizeFormatter

@Composable
fun NetworksScreen(
    state: UiState,
    onSelectRange: (UsageRange) -> Unit,
    onToggle: (NetId) -> Unit,
    onRename: (NetId, String?) -> Unit,
    onPermissionsChanged: () -> Unit,
) {
    val fmt = remember(state.settings) { state.settings.formatter }
    var renaming by remember { mutableStateOf<NetworkUsage?>(null) }
    val wifi = state.networks.filter { it.id.type == NetType.WIFI }
    val mobile = state.networks.filter { it.id.type == NetType.MOBILE }
    val other = state.networks.filter { it.id.type == NetType.OTHER }
    val grandTotal = state.networks.sumOf { it.traffic.total }.coerceAtLeast(1L)
    val hasMystery = wifi.any { it.id.key == NetworkInspector.HIDDEN_WIFI_KEY }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item { ScreenHeader("Scent Map", "Every network your bytes roamed through") }

        item {
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                UsageRange.entries.forEach { r ->
                    FilterChip(selected = state.range == r, onClick = { onSelectRange(r) }, label = { Text(r.label) })
                }
            }
        }

        if (!state.perms.canNameWifiInBackground || hasMystery) {
            item { WifiNameHint(state, onPermissionsChanged) }
        }

        if (state.networks.isEmpty()) {
            item {
                FurCard {
                    Text(Furry.emptyNetworks[(state.range.ordinal) % Furry.emptyNetworks.size], style = MaterialTheme.typography.bodyLarge)
                }
            }
        }

        if (wifi.isNotEmpty()) {
            item { SectionTitle("Wi-Fi dens", R.drawable.ic_wifi, wifi.sumOf { it.traffic.total }, fmt) }
            items(wifi, key = { "w:" + it.id.key }) { n ->
                NetworkRow(n, grandTotal, fmt, state.settings.unitBase, state.expanded[n.id.ref], MaterialTheme.colorScheme.primary, onRename = { renaming = n }) { onToggle(n.id) }
            }
        }
        if (mobile.isNotEmpty()) {
            item { SectionTitle("Mobile carriers", R.drawable.ic_cell, mobile.sumOf { it.traffic.total }, fmt) }
            items(mobile, key = { "m:" + it.id.key }) { n ->
                NetworkRow(n, grandTotal, fmt, state.settings.unitBase, state.expanded[n.id.ref], MaterialTheme.colorScheme.secondary, onRename = { renaming = n }) { onToggle(n.id) }
            }
        }
        if (other.isNotEmpty()) {
            item { SectionTitle("Other trails", R.drawable.ic_paw, other.sumOf { it.traffic.total }, fmt) }
            items(other, key = { "o:" + it.id.key }) { n ->
                NetworkRow(n, grandTotal, fmt, state.settings.unitBase, state.expanded[n.id.ref], MaterialTheme.colorScheme.tertiary, onRename = { renaming = n }) { onToggle(n.id) }
            }
        }

        item {
            val since = state.trackingSince
            Text(
                if (since != null) {
                    "Per-network numbers are sniffed by PawBytes itself (Android doesn't share them), starting ${Dates.mediumDate(since)}."
                } else {
                    "Per-network numbers are sniffed by PawBytes itself, starting from when it was installed. Give it a little while!"
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 6.dp),
            )
        }
    }

    renaming?.let { n ->
        RenameDialog(
            network = n,
            onDismiss = { renaming = null },
            onSave = { name ->
                renaming = null
                onRename(n.id, name)
            },
        )
    }
}

@Composable
private fun RenameDialog(network: NetworkUsage, onDismiss: () -> Unit, onSave: (String?) -> Unit) {
    // Start with the whole name selected so typing replaces it.
    var field by rememberSaveable(stateSaver = TextFieldValue.Saver) {
        mutableStateOf(TextFieldValue(network.id.name, TextRange(0, network.id.name.length)))
    }
    val text = field.text
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Name this den") },
        text = {
            Column {
                Text(
                    "Give \"${network.originalName ?: network.id.name}\" a nickname. It shows up here, on Today and on the widget.",
                    style = MaterialTheme.typography.bodyMedium,
                )
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = field,
                    onValueChange = { field = if (it.text.length <= 32) it else it.copy(text = it.text.take(32)) },
                    singleLine = true,
                    label = { Text("Nickname") },
                    modifier = Modifier.focusRequester(focus),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { onSave(text) }),
                )
            }
        },
        confirmButton = { TextButton(onClick = { onSave(text) }) { Text("Save") } },
        dismissButton = {
            Row {
                if (network.originalName != null) {
                    TextButton(onClick = { onSave(null) }) { Text("Use real name") }
                }
                TextButton(onClick = onDismiss) { Text("Cancel") }
            }
        },
    )
}

@Composable
private fun SectionTitle(title: String, icon: Int, total: Long, fmt: SizeFormatter) {
    Row(Modifier.fillMaxWidth().padding(top = 6.dp, start = 4.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(painterResource(icon), null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        Text(title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
        Text(fmt.format(total), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun NetworkRow(
    n: NetworkUsage,
    grandTotal: Long,
    fmt: SizeFormatter,
    unitBase: Int,
    daily: List<DayTraffic>?,
    color: Color,
    onRename: () -> Unit,
    onClick: () -> Unit,
) {
    val share = n.traffic.total.toDouble() / grandTotal
    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
    ) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    painterResource(
                        when (n.id.type) {
                            NetType.WIFI -> R.drawable.ic_wifi
                            NetType.MOBILE -> R.drawable.ic_cell
                            NetType.OTHER -> R.drawable.ic_paw
                        },
                    ),
                    null,
                    tint = color,
                    modifier = Modifier.size(22.dp),
                )
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(n.id.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        n.originalName?.let { "$it · ${Furry.networkBlurb(share)}" } ?: Furry.networkBlurb(share),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(fmt.format(n.traffic.total), style = MaterialTheme.typography.titleMedium, color = color)
                    Text("%.0f%%".format(share * 100), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Spacer(Modifier.height(10.dp))
            ShareBar(share.toFloat(), color)
            AnimatedVisibility(visible = daily != null) {
                Column {
                    Spacer(Modifier.height(12.dp))
                    Text(
                        "↓ ${fmt.format(n.traffic.rx)} downloaded · ↑ ${fmt.format(n.traffic.tx)} uploaded",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "First sniffed ${Dates.mediumDate(n.firstSeen)} · last seen ${Dates.mediumDate(n.lastSeen)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f),
                        )
                        if (n.id.type != NetType.OTHER) {
                            TextButton(onClick = onRename) { Text("Rename") }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Text("Last 14 days", style = MaterialTheme.typography.labelLarge)
                    val days = daily.orEmpty()
                    val sel = remember(days) { mutableStateOf<Int?>(null) }
                    sel.value?.let { i ->
                        days.getOrNull(i)?.let { d ->
                            Text("${Dates.shortDay(d.dayStart)}: ${fmt.format(d.traffic.total)}", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                    StackedBarChart(
                        entries = days.map {
                            val label = Dates.localDate(it.dayStart).dayOfMonth.toString()
                            if (n.id.type == NetType.MOBILE) BarEntry(label, 0, it.traffic.total) else BarEntry(label, it.traffic.total, 0)
                        },
                        selected = sel.value,
                        onSelect = { sel.value = it },
                        fmt = fmt,
                        unitBase = unitBase,
                        labelEvery = 2,
                        labelFromEnd = true,
                        height = 130.dp,
                    )
                }
            }
        }
    }
}

@Composable
private fun WifiNameHint(state: UiState, onPermissionsChanged: () -> Unit) {
    val context = LocalContext.current
    val perms = state.perms
    val locationLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        onPermissionsChanged()
    }
    val (text, action) = when {
        !perms.fineLocation -> "Android hides Wi-Fi names unless PawBytes has location access, so they show up as \"${NetworkInspector.HIDDEN_WIFI_NAME}\"." to "Allow"
        !perms.locationServicesOn -> "Location is switched off, so Android hides Wi-Fi names." to "Turn on"
        !perms.backgroundLocation -> "Wi-Fi names can only be read while PawBytes is open. Allow location \"all the time\" so ${state.settings.name} can label them in the background." to "Settings"
        else -> "Some traffic was sniffed before PawBytes could see the network name, so it's filed under \"${NetworkInspector.HIDDEN_WIFI_NAME}\"." to null
    }
    FurCard(container = MaterialTheme.colorScheme.tertiaryContainer) {
        Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onTertiaryContainer)
        if (action != null) {
            Spacer(Modifier.height(8.dp))
            FilledTonalButton(onClick = {
                when {
                    !perms.fineLocation -> locationLauncher.launch(
                        arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION),
                    )
                    !perms.locationServicesOn -> Permissions.openLocationSettings(context)
                    else -> Permissions.openAppSettings(context)
                }
            }) { Text(action) }
        }
    }
}
