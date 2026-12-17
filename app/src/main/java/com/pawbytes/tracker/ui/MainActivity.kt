package com.pawbytes.tracker.ui

import android.graphics.drawable.ColorDrawable
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.pawbytes.tracker.R
import com.pawbytes.tracker.ui.components.pawPrintBackground
import com.pawbytes.tracker.ui.screens.AppsScreen
import com.pawbytes.tracker.ui.screens.HistoryScreen
import com.pawbytes.tracker.ui.screens.NetworksScreen
import com.pawbytes.tracker.ui.screens.OnboardingScreen
import com.pawbytes.tracker.ui.screens.SettingsActions
import com.pawbytes.tracker.ui.screens.SettingsScreen
import com.pawbytes.tracker.ui.screens.TodayScreen
import com.pawbytes.tracker.ui.theme.PawTheme
import com.pawbytes.tracker.ui.theme.isDark
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private val vm: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val state by vm.state.collectAsStateWithLifecycle()
            val dark = state.settings.themeMode.isDark()
            PawTheme(coat = state.settings.coat, dark = dark) {
                SystemBars(dark)
                PawApp(vm, state)
            }
        }
        // While the app is on screen: sniff and refresh every minute (and right away on resume,
        // which also picks up permissions granted in Android's settings pages).
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.RESUMED) {
                while (true) {
                    vm.refresh(sample = true)
                    delay(60_000)
                }
            }
        }
    }
}

private enum class Tab(val label: String) {
    TODAY("Today"),
    HISTORY("History"),
    NETWORKS("Networks"),
    APPS("Apps"),
    SETTINGS("Settings"),
}

/** Status / navigation bar icons that match the app's light or dark coat, not just the phone's. */
@Composable
private fun SystemBars(dark: Boolean) {
    val activity = LocalContext.current as? ComponentActivity ?: return
    val background = MaterialTheme.colorScheme.background.toArgb()
    LaunchedEffect(dark, background) {
        val transparent = android.graphics.Color.TRANSPARENT
        val style = if (dark) SystemBarStyle.dark(transparent) else SystemBarStyle.light(transparent, transparent)
        activity.enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
        activity.window.setBackgroundDrawable(ColorDrawable(background))
    }
}

@Composable
private fun PawApp(vm: MainViewModel, state: UiState) {
    var tab by rememberSaveable { mutableStateOf(Tab.TODAY) }
    val pawTint = MaterialTheme.colorScheme.primary.copy(alpha = 0.05f)

    val settingsActions = SettingsActions(
        onMascot = vm::setMascot,
        onName = vm::setName,
        onNameDone = vm::commitName,
        onUnitBase = vm::setUnitBase,
        onUseGb = vm::setUseGb,
        onSource = vm::setSourcePref,
        onInterval = vm::setInterval,
        onClear = vm::clearHistory,
        onPermissionsChanged = vm::refreshPermissions,
        onCoat = vm::setCoat,
        onThemeMode = vm::setThemeMode,
        onWidgetOpacity = vm::setWidgetOpacity,
        onPlanBytes = vm::setPlanBytes,
        onPlanDay = vm::setPlanDay,
        onDailyLimit = vm::setDailyLimit,
        onPlanAlerts = vm::setPlanAlerts,
        onExport = vm::export,
    )

    if (!state.onboardingDone) {
        Scaffold(containerColor = MaterialTheme.colorScheme.background) { padding ->
            Box(Modifier.fillMaxSize().pawPrintBackground(pawTint).padding(padding)) {
                OnboardingScreen(state, settingsActions, onDone = vm::finishOnboarding)
            }
        }
        return
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            NavigationBar(containerColor = MaterialTheme.colorScheme.surfaceContainer) {
                Tab.entries.forEach { t ->
                    NavigationBarItem(
                        selected = tab == t,
                        onClick = { tab = t },
                        label = { Text(t.label, maxLines = 1, softWrap = false) },
                        icon = {
                            val painter = when (t) {
                                Tab.TODAY -> rememberVectorPainter(Icons.Filled.Home)
                                Tab.HISTORY -> rememberVectorPainter(Icons.Filled.DateRange)
                                Tab.NETWORKS -> painterResource(R.drawable.ic_paw)
                                Tab.APPS -> painterResource(R.drawable.ic_bowl)
                                Tab.SETTINGS -> rememberVectorPainter(Icons.Filled.Settings)
                            }
                            Icon(painter, contentDescription = null, modifier = Modifier.size(24.dp))
                        },
                    )
                }
            }
        },
    ) { padding ->
        Box(Modifier.fillMaxSize().pawPrintBackground(pawTint).padding(padding)) {
            when (tab) {
                Tab.TODAY -> TodayScreen(
                    state = state,
                    onSelectDate = vm::selectDate,
                    onRefresh = { vm.refresh(sample = true) },
                    onPermissionsChanged = vm::refreshPermissions,
                )
                Tab.HISTORY -> HistoryScreen(state, onOpenDay = { date ->
                    vm.selectDate(date)
                    tab = Tab.TODAY
                })
                Tab.NETWORKS -> NetworksScreen(
                    state = state,
                    onSelectRange = vm::selectRange,
                    onToggle = vm::toggleNetwork,
                    onRename = vm::renameNetwork,
                    onPermissionsChanged = vm::refreshPermissions,
                )
                Tab.APPS -> AppsScreen(state, onSelectRange = vm::selectAppRange)
                Tab.SETTINGS -> SettingsScreen(state, settingsActions)
            }
        }
    }
}
