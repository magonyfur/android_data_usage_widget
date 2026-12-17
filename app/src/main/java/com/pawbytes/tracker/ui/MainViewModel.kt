package com.pawbytes.tracker.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.pawbytes.tracker.data.DataSource
import com.pawbytes.tracker.data.DayTraffic
import com.pawbytes.tracker.data.DaySummary
import com.pawbytes.tracker.data.DayUsage
import com.pawbytes.tracker.data.NetId
import com.pawbytes.tracker.data.NetworkUsage
import com.pawbytes.tracker.data.SourcePref
import com.pawbytes.tracker.data.UsageRange
import com.pawbytes.tracker.data.UsageRepository
import com.pawbytes.tracker.tracking.NetworkInspector
import com.pawbytes.tracker.tracking.NetworkNow
import com.pawbytes.tracker.tracking.TrackingScheduler
import com.pawbytes.tracker.tracking.TrafficSampler
import com.pawbytes.tracker.util.Mascot
import com.pawbytes.tracker.util.PermState
import com.pawbytes.tracker.util.Permissions
import com.pawbytes.tracker.util.SizeFormatter
import com.pawbytes.tracker.widget.WidgetUpdater
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.LocalDate

data class SettingsSnapshot(
    val mascot: Mascot,
    val name: String,
    val unitBase: Int,
    val useGb: Boolean,
    val sourcePref: SourcePref,
    val intervalMinutes: Int,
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
    val expanded: Map<NetId, List<DayTraffic>> = emptyMap(),
    val net: NetworkNow? = null,
    val trackingSince: Long? = null,
    val source: DataSource = DataSource.SNIFFER,
    val lastRefresh: Long = 0L,
)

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
        val expanded = s.expanded.keys.associateWith { repo.networkDaily(it, 14) }
        val net = NetworkInspector.inspect(getApplication(), prefs)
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
                trackingSince = repo.trackingSince(),
                source = repo.source(),
                lastRefresh = System.currentTimeMillis(),
            )
        }
    }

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

    fun toggleNetwork(id: NetId) {
        if (_state.value.expanded.containsKey(id)) {
            _state.update { it.copy(expanded = it.expanded - id) }
            return
        }
        viewModelScope.launch {
            val days = repo.networkDaily(id, 14)
            _state.update { it.copy(expanded = it.expanded + (id to days)) }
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

    fun clearHistory() {
        viewModelScope.launch {
            repo.clearSniffedData()
            refresh(sample = false)
            WidgetUpdater.updateAll(getApplication())
        }
    }

    private fun settingsChanged(updateWidgets: Boolean) {
        _state.update { it.copy(settings = snapshot()) }
        if (updateWidgets) viewModelScope.launch { WidgetUpdater.updateAll(getApplication()) }
    }
}
