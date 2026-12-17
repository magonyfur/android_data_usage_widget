package com.pawbytes.tracker.tracking

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.os.Build
import android.util.Log
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.pawbytes.tracker.data.Prefs
import com.pawbytes.tracker.widget.WidgetUpdater
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.util.concurrent.TimeUnit

/** Keeps the sniffer running: a periodic worker plus a wake-up on every network change. */
object TrackingScheduler {
    private const val WORK_NAME = "paw_sniffer"
    private const val TAG = "PawTracking"

    @Volatile
    private var callbackRegistered = false

    /** Long-lived scope for broadcast receivers that need to do async work. */
    val receiverScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    fun ensureRunning(context: Context, replaceWork: Boolean = false) {
        schedulePeriodic(context, replaceWork)
        registerNetworkCallback(context)
    }

    fun schedulePeriodic(context: Context, replace: Boolean) {
        val minutes = Prefs(context).intervalMinutes.toLong()
        val request = PeriodicWorkRequestBuilder<SnifferWorker>(minutes, TimeUnit.MINUTES).build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            WORK_NAME,
            if (replace) ExistingPeriodicWorkPolicy.UPDATE else ExistingPeriodicWorkPolicy.KEEP,
            request,
        )
    }

    /**
     * Asks Android to wake [NetworkChangeReceiver] whenever a network connects, even when the app
     * isn't running. Registering the same PendingIntent again replaces the earlier request.
     */
    fun registerNetworkCallback(context: Context) {
        if (callbackRegistered) return
        val app = context.applicationContext
        val cm = app.getSystemService(ConnectivityManager::class.java) ?: return
        val intent = Intent(app, NetworkChangeReceiver::class.java)
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or
            (if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) PendingIntent.FLAG_MUTABLE else 0)
        val pi = PendingIntent.getBroadcast(app, 7, intent, flags)
        val request = NetworkRequest.Builder()
            .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            .build()
        try {
            cm.registerNetworkCallback(request, pi)
            callbackRegistered = true
        } catch (e: RuntimeException) {
            Log.w(TAG, "Couldn't register network callback", e)
        }
    }
}

/** Runs the sniffer every 15+ minutes and refreshes the widgets. */
class SnifferWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        TrackingScheduler.registerNetworkCallback(applicationContext)
        TrafficSampler.sample(applicationContext, "periodic")
        WidgetUpdater.updateAll(applicationContext)
        return Result.success()
    }
}

/** Woken by Android when a network connects: settle the bill for the previous network. */
class NetworkChangeReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val app = context.applicationContext
        val pending = goAsync()
        TrackingScheduler.receiverScope.launch {
            try {
                withTimeoutOrNull(9_000) {
                    TrafficSampler.sample(app, "network-change")
                    WidgetUpdater.updateAll(app)
                }
            } finally {
                pending.finish()
            }
        }
    }
}

/** Restarts tracking after a reboot or an app update. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED && intent.action != Intent.ACTION_MY_PACKAGE_REPLACED) return
        val app = context.applicationContext
        val pending = goAsync()
        TrackingScheduler.receiverScope.launch {
            try {
                TrackingScheduler.ensureRunning(app)
                withTimeoutOrNull(9_000) {
                    TrafficSampler.sample(app, intent.action ?: "boot")
                    WidgetUpdater.updateAll(app)
                }
            } finally {
                pending.finish()
            }
        }
    }
}
