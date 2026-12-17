package com.pawbytes.tracker.data

import android.app.usage.NetworkStatsManager
import android.content.Context
import android.net.ConnectivityManager
import android.os.Build
import com.pawbytes.tracker.util.Permissions

/**
 * Reads Android's own per-network-type accounting. It is exact, survives reboots and goes back
 * to before PawBytes was installed, but needs the "Usage access" special permission and can't
 * tell Wi-Fi networks apart.
 */
class SystemStatsSource(private val context: Context) {
    private val nsm: NetworkStatsManager? = context.getSystemService(NetworkStatsManager::class.java)

    fun hasAccess(): Boolean = nsm != null && Permissions.hasUsageAccess(context)

    /**
     * Mobile totals for "all SIMs" need Android 10+, where apps may pass a null subscriber id.
     * On older versions the sniffer's mobile numbers are used instead.
     */
    fun canQuery(type: NetType): Boolean = when (type) {
        NetType.WIFI -> true
        NetType.MOBILE -> Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q
        NetType.OTHER -> false
    }

    /** Bytes of [type] between [start] and [end], or null if Android refused. */
    fun query(type: NetType, start: Long, end: Long): Traffic? {
        val manager = nsm ?: return null
        if (end <= start || !canQuery(type)) return null
        val legacyType = if (type == NetType.WIFI) ConnectivityManager.TYPE_WIFI else ConnectivityManager.TYPE_MOBILE
        return try {
            @Suppress("DEPRECATION")
            val bucket = manager.querySummaryForDevice(legacyType, null, start, end)
            Traffic(bucket.rxBytes.coerceAtLeast(0), bucket.txBytes.coerceAtLeast(0))
        } catch (_: Exception) {
            // SecurityException without Usage access, RemoteException if the service hiccups.
            null
        }
    }
}
