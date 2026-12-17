package com.pawbytes.tracker.tracking

import android.content.Context
import android.net.TrafficStats
import android.os.SystemClock
import android.provider.Settings
import android.util.Log
import com.pawbytes.tracker.data.Prefs
import com.pawbytes.tracker.data.UsageDb
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.time.ZoneId

/**
 * The sniffer: reads Android's byte counters, works out what changed since last time and stores
 * it per hour and per network. Cheap enough to run on every network change.
 */
object TrafficSampler {
    private const val TAG = "PawSniffer"
    private const val RETENTION_MS = 400L * 24 * SampleMath.HOUR_MS
    private val mutex = Mutex()

    suspend fun sample(context: Context, reason: String) {
        val app = context.applicationContext
        mutex.withLock {
            withContext(Dispatchers.IO) {
                try {
                    sampleLocked(app, reason)
                } catch (e: Exception) {
                    Log.w(TAG, "Sample ($reason) failed", e)
                }
            }
        }
        // Fresh numbers: see whether the data plan needs a warning.
        PlanWatcher.check(app)
    }

    private suspend fun sampleLocked(context: Context, reason: String) {
        val totalRx = TrafficStats.getTotalRxBytes()
        val totalTx = TrafficStats.getTotalTxBytes()
        if (totalRx == TrafficStats.UNSUPPORTED.toLong() || totalTx == TrafficStats.UNSUPPORTED.toLong()) {
            Log.w(TAG, "Traffic counters unsupported on this device")
            return
        }
        val mobileRx = TrafficStats.getMobileRxBytes()
        val mobileTx = TrafficStats.getMobileTxBytes()
        val mobileSupported = mobileRx != TrafficStats.UNSUPPORTED.toLong() && mobileTx != TrafficStats.UNSUPPORTED.toLong()

        val prefs = Prefs(context)
        val net = NetworkInspector.inspect(context, prefs)
        val now = System.currentTimeMillis()
        val input = SampleInput(
            time = now,
            bootId = bootCount(context),
            bootTime = now - SystemClock.elapsedRealtime(),
            counters = Counters(
                totalRx = totalRx,
                totalTx = totalTx,
                mobileRx = if (mobileSupported) mobileRx else 0L,
                mobileTx = if (mobileSupported) mobileTx else 0L,
            ),
            wifi = net.wifi,
            carrier = net.carrier,
            onMobile = net.onMobile,
            mobileCountersSupported = mobileSupported,
        )

        val db = UsageDb.get(context)
        val result = SampleMath.process(db.readState(), input, ZoneId.systemDefault())
        db.applySample(result.rows, result.newState)
        prefs.lastSampleTime = now

        if (now - prefs.lastPrune > 24 * SampleMath.HOUR_MS) {
            db.pruneOlderThan(now - RETENTION_MS)
            prefs.lastPrune = now
        }
        Log.d(TAG, "Sample ($reason): ${result.rows.size} rows, wifi=${net.wifi?.name}, carrier=${net.carrier?.name}")
    }

    private fun bootCount(context: Context): Long =
        Settings.Global.getInt(context.contentResolver, Settings.Global.BOOT_COUNT, -1).toLong()
}
