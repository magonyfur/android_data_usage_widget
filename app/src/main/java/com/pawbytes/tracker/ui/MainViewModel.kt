package com.pawbytes.tracker.ui

import android.app.Application
import android.net.Uri
import android.widget.Toast
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.pawbytes.tracker.data.AppUsage
import com.pawbytes.tracker.data.DataSource
import com.pawbytes.tracker.data.DayTraffic
import com.pawbytes.tracker.data.DaySummary
import com.pawbytes.tracker.data.DayUsage
import com.pawbytes.tracker.data.NetId
import com.pawbytes.tracker.data.NetworkUsage
import com.pawbytes.tracker.data.PlanSettings
import com.pawbytes.tracker.data.PlanStatus
import com.pawbytes.tracker.data.SourcePref
import com.pawbytes.tracker.data.UsageRange
import com.pawbytes.tracker.data.UsageRepository
import com.pawbytes.tracker.data.ref
import com.pawbytes.tracker.theme.Coat
import com.pawbytes.tracker.theme.ThemeMode
import com.pawbytes.tracker.tracking.NetworkInspector
import com.pawbytes.tracker.tracking.NetworkNow
import com.pawbytes.tracker.tracking.PlanWatcher
import com.pawbytes.tracker.tracking.TrackingScheduler
import com.pawbytes.tracker.tracking.TrafficSampler
import com.pawbytes.tracker.util.Mascot
import com.pawbytes.tracker.util.PermState
import com.pawbytes.tracker.util.Permissions
import com.pawbytes.tracker.util.SizeFormatter
import com.pawbytes.tracker.widget.WidgetUpdater
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.time.LocalDate

data class SettingsSnapshot(
    val mascot: Mascot,
    val name: String,
    val unitBase: Int,
    val useGb: Boolean,
    val sourcePref: SourcePref,
    val intervalMinutes: Int,
    val coat: Coat,
    val themeMode: ThemeMode,
    val widgetOpacity: Int,
    val plan: PlanSettings,
) {
    val formatter: SizeFormatter get() = SizeFormatter(unitBase, useGb)
}

data class UiState(
    val onboardingDone: Boolean,
    val settings: SettingsSnapshot,
    val perms: PermState,
    val loading: Boolean = true,
    val selectedDate: LocalDate = LocalDate.now(),
    /** What "today" was at the last reload, to notice midnight passing. */
    val today: LocalDate = LocalDate.now(),
    val day: DaySummary? = null,
    val history: List<DayUsage> = emptyList(),
    val range: UsageRange = UsageRange.WEEK,
    val networks: List<NetworkUsage> = emptyList(),
    /** Expanded network rows (by [ref]) with their last 14 days. */
    val expanded: Map<String, List<DayTraffic>> = emptyMap(),
    val net: NetworkNow? = null,
    /** The current Wi-Fi's name, nickname applied. */
    val wifiName: String? = null,
    val trackingSince: Long? = null,
    val source: DataSource = DataSource.SNIFFER,
    val plan: PlanStatus? = null,
    val appRange: UsageRange = UsageRange.TODAY,
    /** Per-app usage; null without Usage access. */
    val apps: List<AppUsage>? = null,
    val appsLoading: Boolean = true,
    val lastRefresh: Long = 0L,
) {
    /** Yesterday's totals, for comparison on the Today screen. */
    val yesterday: DayUsage? get() = history.getOrNull(history.size - 2)
}

class MainViewModel(app: Application) : AndroidViewModel(app) {
    private val repo = UsageRepository(app)
    private val prefs = repo.prefs
    private val refreshLock = Mutex()

    private val _state = MutableStateFlow(
        UiState(
            onboardingDone = prefs.onboardingDone,
            settings = snapshot(),
            perms = Permissions.state(app),
        ),
    )
    val state: StateFlow<UiState> = _state.asStateFlow()

    private fun snapshot() = SettingsSnapshot(
        mascot = prefs.mascot,
        name = prefs.mascotName,
        unitBase = prefs.unitBase,
        useGb = prefs.useGbForLarge,
        sourcePref = prefs.sourcePref,
        intervalMinutes = prefs.intervalMinutes,
        coat = prefs.coat,
        themeMode = prefs.themeMode,
        widgetOpacity = prefs.widgetOpacity,
        plan = repo.planSettings(),
    )

    /** Takes a fresh sniff (optional), then reloads everything on screen. */
    fun refresh(sample: Boolean = true) {
        viewModelScope.launch {
            refreshLock.withLock {
                val app = getApplication<Application>()
                _state.update { it.copy(perms = Permissions.state(app)) }
                if (sample) TrafficSampler.sample(app, "app")
                reloadAll()
                if (sample) WidgetUpdater.updateAll(app)
            }
        }
    }

    private suspend fun reloadAll() {
        val s = _state.value
        val today = LocalDate.now()
        // Keep following "today" when midnight passes while the app is open.
        val date = when {
            s.selectedDate == s.today -> today
            s.selectedDate.isAfter(today) -> today
            else -> s.selectedDate
        }
        val day = repo.day(date)
        val history = repo.recentDays(30)
        val networks = repo.networks(s.range)
        val expanded = expandedFor(networks, s.expanded.keys)
        val net = NetworkInspector.inspect(getApplication(), prefs)
        val plan = repo.planStatus()
        val apps = repo.appUsage(s.appRange)
        _state.update {
            it.copy(
                loading = false,
                selectedDate = date,
                today = today,
                day = day,
                history = history,
                networks = networks,
                expanded = expanded,
                net = net,
                wifiName = repo.named(net.wifi)?.name,
                trackingSince = repo.trackingSince(),
                source = repo.source(),
                plan = plan,
                apps = apps,
                appsLoading = false,
                lastRefresh = System.currentTimeMillis(),
            )
        }
    }

    private suspend fun expandedFor(networks: List<NetworkUsage>, refs: Set<String>): Map<String, List<DayTraffic>> =
        networks.filter { it.id.ref in refs }.associate { it.id.ref to repo.networkDaily(it.id, 14) }

    fun selectDate(date: LocalDate) {
        val today = LocalDate.now()
        val d = if (date.isAfter(today)) today else date
        _state.update { it.copy(selectedDate = d) }
        viewModelScope.launch {
            val day = repo.day(d)
            _state.update { if (it.selectedDate == d) it.copy(day = day) else it }
        }
    }

    fun selectRange(range: UsageRange) {
        _state.update { it.copy(range = range) }
        viewModelScope.launch {
            val networks = repo.networks(range)
            _state.update { if (it.range == range) it.copy(networks = networks) else it }
        }
    }

    fun selectAppRange(range: UsageRange) {
        _state.update { it.copy(appRange = range, appsLoading = true) }
        viewModelScope.launch {
            val apps = repo.appUsage(range)
            _state.update { if (it.appRange == range) it.copy(apps = apps, appsLoading = false) else it }
        }
    }

    fun toggleNetwork(id: NetId) {
        val ref = id.ref
        if (_state.value.expanded.containsKey(ref)) {
            _state.update { it.copy(expanded = it.expanded - ref) }
            return
        }
        viewModelScope.launch {
            val days = repo.networkDaily(id, 14)
            _state.update { it.copy(expanded = it.expanded + (ref to days)) }
        }
    }

    fun renameNetwork(id: NetId, nickname: String?) {
        viewModelScope.launch {
            repo.setNickname(id, nickname)
            val s = _state.value
            val networks = repo.networks(s.range)
            _state.update {
                it.copy(networks = networks, wifiName = repo.named(it.net?.wifi)?.name)
            }
            WidgetUpdater.updateAll(getApplication())
        }
    }

    fun refreshPermissions() {
        val app = getApplication<Application>()
        _state.update { it.copy(perms = Permissions.state(app)) }
        refresh(sample = true)
    }

    fun finishOnboarding() {
        prefs.onboardingDone = true
        _state.update { it.copy(onboardingDone = true) }
        refresh(sample = true)
    }

    fun setMascot(mascot: Mascot) {
        prefs.mascot = mascot
        settingsChanged(updateWidgets = true)
    }

    fun setName(name: String) {
        prefs.mascotName = name
        _state.update { it.copy(settings = it.settings.copy(name = name)) }
    }

    /** Called when the name field loses focus / onboarding ends, so the widget picks it up. */
    fun commitName() = settingsChanged(updateWidgets = true)

    fun setUnitBase(base: Int) {
        prefs.unitBase = base
        settingsChanged(updateWidgets = true)
    }

    fun setUseGb(enabled: Boolean) {
        prefs.useGbForLarge = enabled
        settingsChanged(updateWidgets = true)
    }

    fun setSourcePref(pref: SourcePref) {
        prefs.sourcePref = pref
        settingsChanged(updateWidgets = true)
        refresh(sample = false)
    }

    fun setInterval(minutes: Int) {
        prefs.intervalMinutes = minutes
        TrackingScheduler.schedulePeriodic(getApplication(), replace = true)
        settingsChanged(updateWidgets = false)
    }

    fun setCoat(coat: Coat) {
        prefs.coat = coat
        settingsChanged(updateWidgets = true)
    }

    fun setThemeMode(mode: ThemeMode) {
        prefs.themeMode = mode
        settingsChanged(updateWidgets = true)
    }

    fun setWidgetOpacity(percent: Int) {
        prefs.widgetOpacity = percent
        settingsChanged(updateWidgets = true)
    }

    fun setPlanBytes(bytes: Long) {
        prefs.planBytes = bytes
        planChanged()
    }

    fun setPlanDay(day: Int) {
        prefs.planCycleDay = day
        planChanged()
    }

    fun setDailyLimit(bytes: Long) {
        prefs.dailyLimitBytes = bytes
        planChanged()
    }

    fun setPlanAlerts(enabled: Boolean) {
        prefs.planAlerts = enabled
        planChanged()
    }

    private fun planChanged() {
        settingsChanged(updateWidgets = true)
        viewModelScope.launch {
            val plan = repo.planStatus()
            _state.update { it.copy(plan = plan) }
            PlanWatcher.check(getApplication())
        }
    }

    fun clearHistory() {
        viewModelScope.launch {
            repo.clearSniffedData()
            refresh(sample = false)
            WidgetUpdater.updateAll(getApplication())
        }
    }

    /** Writes a CSV export to a document the user picked. */
    fun export(uri: Uri, networks: Boolean) {
        val app = getApplication<Application>()
        viewModelScope.launch {
            val ok = try {
                val csv = if (networks) repo.networkCsv() else repo.dailyCsv(EXPORT_DAYS)
                withContext(Dispatchers.IO) {
                    app.contentResolver.openOutputStream(uri, "wt")?.use { it.write(csv.toByteArray()) } != null
                }
            } catch (_: Exception) {
                false
            }
            val name = _state.value.settings.name
            Toast.makeText(
                app,
                if (ok) "$name packed your data into a CSV! 🐾" else "Couldn't save the file. *sad ears*",
                Toast.LENGTH_SHORT,
            ).show()
        }
    }

    private fun settingsChanged(updateWidgets: Boolean) {
        _state.update { it.copy(settings = snapshot()) }
        if (updateWidgets) viewModelScope.launch { WidgetUpdater.updateAll(getApplication()) }
    }

    companion object {
        const val EXPORT_DAYS = 90
    }
}
