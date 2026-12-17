package com.pawbytes.tracker.data

import android.content.Context
import android.content.SharedPreferences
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
        private const val KEY_LAST_PRUNE = "last_prune"
        private const val KEY_LAST_SAMPLE = "last_sample"
        private const val KEY_SSID_HANDLE = "ssid_handle"
        private const val KEY_SSID_NAME = "ssid_name"
    }
}
