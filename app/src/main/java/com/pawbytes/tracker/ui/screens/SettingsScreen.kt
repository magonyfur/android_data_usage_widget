package com.pawbytes.tracker.ui.screens

import android.Manifest
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pawbytes.tracker.BuildConfig
import com.pawbytes.tracker.R
import com.pawbytes.tracker.data.SourcePref
import com.pawbytes.tracker.ui.UiState
import com.pawbytes.tracker.theme.Coat
import com.pawbytes.tracker.theme.ThemeMode
import com.pawbytes.tracker.ui.components.CoatPicker
import com.pawbytes.tracker.ui.components.FurCard
import com.pawbytes.tracker.ui.components.PermissionsCard
import com.pawbytes.tracker.ui.components.ScreenHeader
import com.pawbytes.tracker.ui.components.ThemeModeChips
import com.pawbytes.tracker.ui.theme.isDark
import com.pawbytes.tracker.util.Mascot
import com.pawbytes.tracker.util.Permissions

data class SettingsActions(
    val onMascot: (Mascot) -> Unit,
    val onName: (String) -> Unit,
    val onNameDone: () -> Unit,
    val onUnitBase: (Int) -> Unit,
    val onUseGb: (Boolean) -> Unit,
    val onSource: (SourcePref) -> Unit,
    val onInterval: (Int) -> Unit,
    val onClear: () -> Unit,
    val onPermissionsChanged: () -> Unit,
    val onCoat: (Coat) -> Unit,
    val onThemeMode: (ThemeMode) -> Unit,
    val onWidgetOpacity: (Int) -> Unit,
    val onPlanBytes: (Long) -> Unit,
    val onPlanDay: (Int) -> Unit,
    val onDailyLimit: (Long) -> Unit,
    val onPlanAlerts: (Boolean) -> Unit,
    val onExport: (Uri, Boolean) -> Unit,
)

@Composable
fun SettingsScreen(state: UiState, actions: SettingsActions) {
    val s = state.settings
    var confirmClear by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item { ScreenHeader("Grooming Station", "Settings & permissions") }

        item {
            FurCard(title = "Your sniffing buddy", icon = painterResource(R.drawable.ic_paw)) {
                MascotPicker(s.mascot, actions.onMascot)
                Spacer(Modifier.height(12.dp))
                NameField(s.name, actions.onName, actions.onNameDone)
            }
        }

        item {
            FurCard(title = "Coat & colours", icon = painterResource(R.drawable.ic_paw)) {
                CoatPicker(s.coat, s.themeMode.isDark(), actions.onCoat)
                Spacer(Modifier.height(14.dp))
                Text("Light or dark", style = MaterialTheme.typography.labelLarge)
                ThemeModeChips(s.themeMode, actions.onThemeMode)
                Spacer(Modifier.height(10.dp))
                Text("Widget background", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(100 to "Solid", 80 to "80%", 60 to "60%", 40 to "40%").forEach { (v, label) ->
                        FilterChip(s.widgetOpacity == v, onClick = { actions.onWidgetOpacity(v) }, label = { Text(label) })
                    }
                }
                Text(
                    "The widget follows your coat too. Lower values let your wallpaper peek through.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        item { PlanSettingsCard(state, actions) }

        item { PermissionsCard(state.perms, s.name, actions.onPermissionsChanged) }

        item {
            FurCard(title = "Units", icon = painterResource(R.drawable.ic_paw)) {
                Text("1 MB is…", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(s.unitBase == 1000, onClick = { actions.onUnitBase(1000) }, label = { Text("1,000,000 bytes") })
                    FilterChip(s.unitBase == 1024, onClick = { actions.onUnitBase(1024) }, label = { Text("1,048,576 bytes") })
                }
                Text(
                    "1,000,000 matches Android's own data usage screen.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Show GB for big numbers", style = MaterialTheme.typography.titleSmall)
                        Text(
                            "Off keeps everything in MB.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(checked = s.useGb, onCheckedChange = actions.onUseGb)
                }
            }
        }

        item {
            FurCard(title = "Where totals come from", icon = painterResource(R.drawable.ic_wifi)) {
                SourceOption(
                    "Automatic",
                    "Android's counters when Usage access is granted, otherwise the sniffer.",
                    s.sourcePref == SourcePref.AUTO,
                ) { actions.onSource(SourcePref.AUTO) }
                SourceOption(
                    "Sniffer only",
                    "Only count what PawBytes itself measured.",
                    s.sourcePref == SourcePref.SNIFFER,
                ) { actions.onSource(SourcePref.SNIFFER) }
                Spacer(Modifier.height(10.dp))
                Text("Background sniff every…", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(15, 30, 60).forEach { m ->
                        FilterChip(s.intervalMinutes == m, onClick = { actions.onInterval(m) }, label = { Text("$m min") })
                    }
                }
                Text(
                    "PawBytes also sniffs whenever you connect to a network, so hours and networks stay accurate.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        item {
            val today = java.time.LocalDate.now()
            val dailyLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
                if (uri != null) actions.onExport(uri, false)
            }
            val networkLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
                if (uri != null) actions.onExport(uri, true)
            }
            FurCard(title = "Sniffed data", icon = painterResource(R.drawable.ic_paw)) {
                Text(
                    "Everything stays on this phone. History older than about 13 months is tidied away automatically.",
                    style = MaterialTheme.typography.bodyMedium,
                )
                Spacer(Modifier.height(10.dp))
                Text("Export as CSV (opens in any spreadsheet)", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilledTonalButton(onClick = { dailyLauncher.launch("pawbytes-daily-$today.csv") }) { Text("Daily totals") }
                    FilledTonalButton(onClick = { networkLauncher.launch("pawbytes-networks-$today.csv") }) { Text("Network log") }
                }
                Spacer(Modifier.height(6.dp))
                OutlinedButton(onClick = { confirmClear = true }) { Text("Clear sniffed history") }
            }
        }

        item {
            FurCard(title = "About", icon = painterResource(R.drawable.ic_fox)) {
                Text("PawBytes ${BuildConfig.VERSION_NAME}", style = MaterialTheme.typography.titleSmall)
                Text(
                    "A furry little data tracker. ${s.mascot.emoji} ${s.name} keeps a nose on your Wi-Fi and mobile data, hour by hour and network by network. " +
                        "Font: Fredoka (SIL Open Font License).",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        item { Spacer(Modifier.height(8.dp)) }
    }

    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text("Clear sniffed history?") },
            text = {
                Text(
                    "${s.name} will forget the per-hour and per-network numbers it collected. Android's own counters (Usage access) aren't affected.",
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    confirmClear = false
                    actions.onClear()
                }) { Text("Clear") }
            },
            dismissButton = { TextButton(onClick = { confirmClear = false }) { Text("Keep") } },
        )
    }
}

@Composable
fun MascotPicker(selected: Mascot, onPick: (Mascot) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Mascot.entries.chunked(5).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                row.forEach { m ->
                    val isSel = m == selected
                    Box(
                        Modifier
                            .size(54.dp)
                            .clip(CircleShape)
                            .background(
                                if (isSel) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
                            )
                            .border(
                                width = if (isSel) 2.dp else 0.dp,
                                color = if (isSel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHigh,
                                shape = CircleShape,
                            )
                            .selectable(selected = isSel, role = Role.RadioButton, onClick = { onPick(m) }),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(m.emoji, fontSize = 28.sp)
                    }
                }
            }
        }
        Text(
            "${selected.displayName} · ${selected.sound}",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
fun NameField(name: String, onName: (String) -> Unit, onDone: () -> Unit) {
    val keyboard = LocalSoftwareKeyboardController.current
    var text by rememberSaveable { mutableStateOf(name) }
    var wasFocused by remember { mutableStateOf(false) }
    OutlinedTextField(
        value = text,
        onValueChange = {
            text = it.take(20)
            onName(text)
        },
        label = { Text("Buddy's name") },
        singleLine = true,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
        // Hide the keyboard but keep focus: clearing focus lets a hardware Enter
        // key land on (and click) whatever happens to be focusable on screen.
        keyboardActions = KeyboardActions(onDone = {
            keyboard?.hide()
            onDone()
        }),
        modifier = Modifier
            .fillMaxWidth()
            .onFocusChanged {
                if (wasFocused && !it.isFocused) onDone()
                wasFocused = it.isFocused
            },
    )
}

@Composable
private fun SourceOption(title: String, body: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .clickable(onClick = onClick)
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = selected, onClick = onClick)
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(body, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun PlanSettingsCard(state: UiState, actions: SettingsActions) {
    val s = state.settings
    val plan = s.plan
    val context = LocalContext.current
    val notifLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (!granted) Permissions.openNotificationSettings(context)
        actions.onPermissionsChanged()
    }
    FurCard(title = "Mobile data plan", icon = painterResource(R.drawable.ic_cell)) {
        Text(
            "Tell ${s.name} your allowance and it'll keep score, work out a daily budget and warn you before you run out.",
            style = MaterialTheme.typography.bodyMedium,
        )
        Spacer(Modifier.height(12.dp))
        DataAmountField(
            label = "Monthly allowance",
            bytes = plan.cycleBytes,
            unitBase = s.unitBase,
            onBytes = actions.onPlanBytes,
        )
        Spacer(Modifier.height(10.dp))
        NumberField(
            label = "Resets on day of month",
            value = plan.cycleDay,
            range = 1..31,
            onValue = actions.onPlanDay,
        )
        Spacer(Modifier.height(10.dp))
        DataAmountField(
            label = "Daily limit (optional)",
            bytes = plan.dailyBytes,
            unitBase = s.unitBase,
            onBytes = actions.onDailyLimit,
        )
        Text(
            "Leave a box empty to switch that limit off.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Warn me at 80% and 100%", style = MaterialTheme.typography.titleSmall)
                Text(
                    "A notification, once per limit per cycle (or per day).",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Switch(checked = plan.alerts, onCheckedChange = { on ->
                actions.onPlanAlerts(on)
                if (on && !state.perms.notifications && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
            })
        }
        if (plan.alerts && plan.enabled && !state.perms.notifications) {
            Spacer(Modifier.height(8.dp))
            FilledTonalButton(onClick = {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                } else {
                    Permissions.openNotificationSettings(context)
                }
            }) { Text("Allow notifications") }
        }
    }
}

/** Amount of data typed in MB or GB; empty or 0 means "off". Saved when editing finishes. */
@Composable
private fun DataAmountField(label: String, bytes: Long, unitBase: Int, onBytes: (Long) -> Unit) {
    val mb = unitBase.toLong() * unitBase
    val gb = mb * unitBase
    var inGb by rememberSaveable { mutableStateOf(bytes >= gb && bytes % (gb / 10) == 0L) }
    fun show(b: Long, gbUnit: Boolean): String {
        if (b <= 0) return ""
        val v = b.toDouble() / (if (gbUnit) gb else mb)
        return if (v == Math.floor(v)) v.toLong().toString() else "%.2f".format(java.util.Locale.ROOT, v).trimEnd('0').trimEnd('.')
    }
    var text by rememberSaveable(bytes, unitBase) { mutableStateOf(show(bytes, inGb)) }
    fun commit() {
        val v = text.replace(',', '.').toDoubleOrNull()
        val newBytes = if (v == null || v <= 0) 0L else (v * (if (inGb) gb else mb)).toLong()
        if (newBytes != bytes) onBytes(newBytes)
    }
    CommitField(
        value = text,
        onValueChange = { text = it.filter { c -> c.isDigit() || c == '.' || c == ',' }.take(9) },
        label = label,
        onCommit = ::commit,
        keyboardType = KeyboardType.Decimal,
        trailing = {
            TextButton(onClick = {
                inGb = !inGb
                commit()
            }) { Text(if (inGb) "GB" else "MB") }
        },
    )
}

@Composable
private fun NumberField(label: String, value: Int, range: IntRange, onValue: (Int) -> Unit) {
    var text by rememberSaveable(value) { mutableStateOf(value.toString()) }
    CommitField(
        value = text,
        onValueChange = { text = it.filter(Char::isDigit).take(2) },
        label = label,
        onCommit = {
            val v = text.toIntOrNull()?.coerceIn(range) ?: value
            text = v.toString()
            if (v != value) onValue(v)
        },
        keyboardType = KeyboardType.Number,
    )
}

/** Text field that saves when the keyboard's Done is pressed or focus leaves it. */
@Composable
private fun CommitField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    onCommit: () -> Unit,
    keyboardType: KeyboardType,
    trailing: @Composable (() -> Unit)? = null,
) {
    val keyboard = LocalSoftwareKeyboardController.current
    var wasFocused by remember { mutableStateOf(false) }
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        singleLine = true,
        trailingIcon = trailing,
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType, imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = {
            keyboard?.hide()
            onCommit()
        }),
        modifier = Modifier
            .fillMaxWidth()
            .onFocusChanged {
                if (wasFocused && !it.isFocused) onCommit()
                wasFocused = it.isFocused
            },
    )
}
