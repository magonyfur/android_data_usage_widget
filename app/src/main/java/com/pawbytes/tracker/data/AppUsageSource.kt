package com.pawbytes.tracker.data

import android.app.usage.NetworkStats
import android.app.usage.NetworkStatsManager
import android.content.Context
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.os.Build
import android.os.Process
import com.pawbytes.tracker.util.Permissions

/** Data used by one app (or one of Android's special buckets) over some range. */
data class AppUsage(
    val uid: Int,
    /** Package whose icon to show, if there is one. */
    val packageName: String?,
    val label: String,
    val wifi: Traffic,
    val mobile: Traffic,
) {
    val total: Long get() = wifi.total + mobile.total
}

/**
 * Per-app numbers from Android's own accounting. Needs Usage access; mobile per app needs
 * Android 10+ (older versions want the SIM's subscriber id, which needs a phone permission).
 */
class AppUsageSource(private val context: Context) {
    private val nsm: NetworkStatsManager? = context.getSystemService(NetworkStatsManager::class.java)
    private val pm: PackageManager = context.packageManager

    fun hasAccess(): Boolean = nsm != null && Permissions.hasUsageAccess(context)

    /** Usage per app in [start, end), biggest first, or null without access. */
    fun query(start: Long, end: Long): List<AppUsage>? {
        val manager = nsm ?: return null
        if (!hasAccess() || end <= start) return null
        val wifi = HashMap<Int, Traffic>()
        val mobile = HashMap<Int, Traffic>()
        @Suppress("DEPRECATION")
        val okWifi = collect(manager, ConnectivityManager.TYPE_WIFI, start, end, wifi)
        val okMobile = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q &&
            @Suppress("DEPRECATION")
            collect(manager, ConnectivityManager.TYPE_MOBILE, start, end, mobile)
        if (!okWifi && !okMobile) return null

        val labels = HashMap<Int, Pair<String?, String>>()
        return (wifi.keys + mobile.keys)
            .map { uid ->
                val (pkg, label) = labels.getOrPut(uid) { describe(uid) }
                AppUsage(uid, pkg, label, wifi[uid] ?: Traffic.ZERO, mobile[uid] ?: Traffic.ZERO)
            }
            .filter { it.total > 0 }
            // Several system uids can share one label ("Android system"): merge them.
            .groupBy { it.packageName to it.label }
            .map { (_, list) ->
                list.reduce { a, b -> a.copy(wifi = a.wifi + b.wifi, mobile = a.mobile + b.mobile) }
            }
            .sortedByDescending { it.total }
    }

    private fun collect(manager: NetworkStatsManager, type: Int, start: Long, end: Long, into: HashMap<Int, Traffic>): Boolean =
        try {
            manager.querySummary(type, null, start, end).use { stats ->
                val bucket = NetworkStats.Bucket()
                while (stats.hasNextBucket()) {
                    stats.getNextBucket(bucket)
                    val t = Traffic(bucket.rxBytes.coerceAtLeast(0), bucket.txBytes.coerceAtLeast(0))
                    into[bucket.uid] = (into[bucket.uid] ?: Traffic.ZERO) + t
                }
            }
            true
        } catch (_: Exception) {
            // SecurityException without access, or the stats service having a moment.
            false
        }

    /** (package for the icon, human name) for a uid. */
    private fun describe(uid: Int): Pair<String?, String> {
        when (uid) {
            NetworkStats.Bucket.UID_REMOVED -> return null to "Uninstalled apps"
            NetworkStats.Bucket.UID_TETHERING -> return null to "Hotspot & tethering"
            Process.ROOT_UID, Process.SYSTEM_UID -> return "android" to "Android system"
        }
        val packages = try {
            pm.getPackagesForUid(uid)
        } catch (_: Exception) {
            null
        }
        if (packages.isNullOrEmpty()) {
            // Shared system uids (media, Wi-Fi, DNS...) and apps Android hides from us.
            return null to if (uid < Process.FIRST_APPLICATION_UID) "Android system services" else "Other app ($uid)"
        }
        val labelled = packages.mapNotNull { pkg ->
            try {
                pkg to pm.getApplicationInfo(pkg, 0).loadLabel(pm).toString()
            } catch (_: PackageManager.NameNotFoundException) {
                null
            }
        }.sortedBy { it.second.lowercase() }
        val first = labelled.firstOrNull() ?: return packages.first() to packages.first()
        return if (labelled.size == 1) first else first.first to "${first.second} + ${labelled.size - 1} more"
    }
}
