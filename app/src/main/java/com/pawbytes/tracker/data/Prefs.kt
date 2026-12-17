package com.pawbytes.tracker.data

import android.content.Context
import android.content.SharedPreferences
import com.pawbytes.tracker.theme.Coat
import com.pawbytes.tracker.theme.ThemeMode
import com.pawbytes.tracker.util.Mascot

/** Which source the Wi-Fi / mobile totals should come from. */
enum class SourcePref { AUTO, SYSTEM, SNIFFER }

/** User settings plus a tiny cache, backed by SharedPreferences. */
class Prefs(context: Context) {
    private val sp: SharedPreferences =
        context.applicationContext.getSharedPreferences("pawbytes", Context.MODE_PRIVATE)

    var mascot: Mascot
        get() = Mascot.entries.firstOrNull { it.name == sp.getString(KEY_MASCOT, null) } ?: Mascot.FOX
        set(value) = sp.edit().putString(KEY_MASCOT, value.name).apply()

    var mascotName: String
        get() = sp.getString(KEY_MASCOT_NAME, null)?.takeIf { it.isNotBlank() } ?: DEFAULT_NAME
        set(value) = sp.edit().putString(KEY_MASCOT_NAME, value.trim().take(20)).apply()

    /** Bytes per kilobyte: 1000 (like Android's Settings) or 1024. */
    var unitBase: Int
        get() = if (sp.getInt(KEY_UNIT_BASE, 1000) == 1024) 1024 else 1000
        set(value) = sp.edit().putInt(KEY_UNIT_BASE, if (value == 1024) 1024 else 1000).apply()

    /** Switch to GB once a value passes 1000 MB. Off by default: everything stays in MB. */
    var useGbForLarge: Boolean
        get() = sp.getBoolean(KEY_USE_GB, false)
        set(value) = sp.edit().putBoolean(KEY_USE_GB, value).apply()

    var sourcePref: SourcePref
        get() = SourcePref.entries.firstOrNull { it.name == sp.getString(KEY_SOURCE, null) } ?: SourcePref.AUTO
        set(value) = sp.edit().putString(KEY_SOURCE, value.name).apply()

    /** How often the background sniffer runs, in minutes (WorkManager's floor is 15). */
    var intervalMinutes: Int
        get() = sp.getInt(KEY_INTERVAL, 15).coerceIn(15, 120)
        set(value) = sp.edit().putInt(KEY_INTERVAL, value.coerceIn(15, 120)).apply()

    /** Colour theme for the app and the widget. */
    var coat: Coat
        get() = Coat.fromName(sp.getString(KEY_COAT, null))
        set(value) = sp.edit().putString(KEY_COAT, value.name).apply()

    var themeMode: ThemeMode
        get() = ThemeMode.entries.firstOrNull { it.name == sp.getString(KEY_THEME_MODE, null) } ?: ThemeMode.SYSTEM
        set(value) = sp.edit().putString(KEY_THEME_MODE, value.name).apply()

    /** Widget background opacity in percent (the text and chart always stay fully opaque). */
    var widgetOpacity: Int
        get() = sp.getInt(KEY_WIDGET_OPACITY, 100).coerceIn(30, 100)
        set(value) = sp.edit().putInt(KEY_WIDGET_OPACITY, value.coerceIn(30, 100)).apply()

    /** Mobile data allowance per billing cycle, in bytes; 0 means no plan. */
    var planBytes: Long
        get() = sp.getLong(KEY_PLAN_BYTES, 0L).coerceAtLeast(0L)
        set(value) = sp.edit().putLong(KEY_PLAN_BYTES, value.coerceAtLeast(0L)).apply()

    /** Day of the month the plan resets (1–31; short months use their last day). */
    var planCycleDay: Int
        get() = sp.getInt(KEY_PLAN_DAY, 1).coerceIn(1, 31)
        set(value) = sp.edit().putInt(KEY_PLAN_DAY, value.coerceIn(1, 31)).apply()

    /** Optional daily mobile allowance, in bytes; 0 means none. */
    var dailyLimitBytes: Long
        get() = sp.getLong(KEY_DAILY_LIMIT, 0L).coerceAtLeast(0L)
        set(value) = sp.edit().putLong(KEY_DAILY_LIMIT, value.coerceAtLeast(0L)).apply()

    var planAlerts: Boolean
        get() = sp.getBoolean(KEY_PLAN_ALERTS, true)
        set(value) = sp.edit().putBoolean(KEY_PLAN_ALERTS, value).apply()

    /** Highest alert level (0, 80, 100) already sent for the cycle that started at [key]. */
    fun alertLevel(prefix: String, key: Long): Int =
        if (sp.getLong("${prefix}_key", Long.MIN_VALUE) == key) sp.getInt("${prefix}_level", 0) else 0

    fun setAlertLevel(prefix: String, key: Long, level: Int) {
        sp.edit().putLong("${prefix}_key", key).putInt("${prefix}_level", level).apply()
    }

    var onboardingDone: Boolean
        get() = sp.getBoolean(KEY_ONBOARDED, false)
        set(value) = sp.edit().putBoolean(KEY_ONBOARDED, value).apply()

    var lastPrune: Long
        get() = sp.getLong(KEY_LAST_PRUNE, 0L)
        set(value) = sp.edit().putLong(KEY_LAST_PRUNE, value).apply()

    var lastSampleTime: Long
        get() = sp.getLong(KEY_LAST_SAMPLE, 0L)
        set(value) = sp.edit().putLong(KEY_LAST_SAMPLE, value).apply()

    /**
     * Remembers which SSID a connection (identified by Android's network handle, which stays the
     * same for as long as that connection lasts) had, so a sample taken while the name is hidden
     * can still be labelled.
     */
    fun rememberSsid(networkHandle: Long, ssid: String) {
        sp.edit().putLong(KEY_SSID_HANDLE, networkHandle).putString(KEY_SSID_NAME, ssid).apply()
    }

    fun cachedSsid(networkHandle: Long): String? =
        if (sp.getLong(KEY_SSID_HANDLE, Long.MIN_VALUE) == networkHandle) sp.getString(KEY_SSID_NAME, null) else null

    companion object {
        const val DEFAULT_NAME = "Byte"

        private const val KEY_MASCOT = "mascot"
        private const val KEY_MASCOT_NAME = "mascot_name"
        private const val KEY_UNIT_BASE = "unit_base"
        private const val KEY_USE_GB = "use_gb"
        private const val KEY_SOURCE = "source"
        private const val KEY_INTERVAL = "interval"
        private const val KEY_ONBOARDED = "onboarded"
        private const val KEY_COAT = "coat"
        private const val KEY_THEME_MODE = "theme_mode"
        private const val KEY_WIDGET_OPACITY = "widget_opacity"
        private const val KEY_PLAN_BYTES = "plan_bytes"
        private const val KEY_PLAN_DAY = "plan_day"
        private const val KEY_DAILY_LIMIT = "daily_limit"
        private const val KEY_PLAN_ALERTS = "plan_alerts"
        private const val KEY_LAST_PRUNE = "last_prune"
        private const val KEY_LAST_SAMPLE = "last_sample"
        private const val KEY_SSID_HANDLE = "ssid_handle"
        private const val KEY_SSID_NAME = "ssid_name"
    }
}
