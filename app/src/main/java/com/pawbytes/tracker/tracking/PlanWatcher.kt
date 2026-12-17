package com.pawbytes.tracker.tracking

import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.pawbytes.tracker.R
import com.pawbytes.tracker.data.PlanMath
import com.pawbytes.tracker.data.PlanStatus
import com.pawbytes.tracker.data.UsageRepository
import com.pawbytes.tracker.theme.CoatColors
import com.pawbytes.tracker.ui.MainActivity
import com.pawbytes.tracker.util.SizeFormatter
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

/** Sends a notification when mobile data passes 80% / 100% of the plan or the daily limit. */
object PlanWatcher {
    private const val TAG = "PawPlan"
    const val CHANNEL_ID = "plan_alerts"
    private const val CYCLE = "alert_cycle"
    private const val DAILY = "alert_day"

    suspend fun check(context: Context) {
        try {
            val repo = UsageRepository(context)
            val status = repo.planStatus() ?: return
            if (!status.settings.alerts) return
            if (!NotificationManagerCompat.from(context).areNotificationsEnabled()) return
            val prefs = repo.prefs
            if (status.settings.hasCycle) {
                val level = PlanMath.alertLevel(status.cycleFraction)
                val key = status.cycleStart.toEpochDay()
                if (level > prefs.alertLevel(CYCLE, key)) {
                    prefs.setAlertLevel(CYCLE, key, level)
                    notify(context, NOTIFY_CYCLE, cycleText(repo, status, level))
                }
            }
            if (status.settings.hasDaily) {
                val level = PlanMath.alertLevel(status.dailyFraction)
                val key = java.time.LocalDate.now().toEpochDay()
                if (level > prefs.alertLevel(DAILY, key)) {
                    prefs.setAlertLevel(DAILY, key, level)
                    notify(context, NOTIFY_DAILY, dailyText(repo, status, level))
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "Plan check failed", e)
        }
    }

    private fun cycleText(repo: UsageRepository, s: PlanStatus, level: Int): Pair<String, String> {
        val p = repo.prefs
        val fmt = SizeFormatter(p.unitBase, p.useGbForLarge)
        val resets = s.cycleEnd.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM))
        return if (level >= 100) {
            "${p.mascot.emoji} Mobile plan used up!" to
                "${p.mascotName} counted ${fmt.format(s.cycleUsed)} of your ${fmt.format(s.settings.cycleBytes)} plan. It resets on $resets. *ears droop*"
        } else {
            "${p.mascot.emoji} 80% of your mobile plan is gone" to
                "${p.mascotName} sniffed ${fmt.format(s.cycleUsed)} of ${fmt.format(s.settings.cycleBytes)}. " +
                "${fmt.format(s.cycleLeft)} left until $resets."
        }
    }

    private fun dailyText(repo: UsageRepository, s: PlanStatus, level: Int): Pair<String, String> {
        val p = repo.prefs
        val fmt = SizeFormatter(p.unitBase, p.useGbForLarge)
        return if (level >= 100) {
            "${p.mascot.emoji} Daily mobile limit reached" to
                "${fmt.format(s.todayUsed)} of mobile data today (limit ${fmt.format(s.settings.dailyBytes)}). Time to find a Wi-Fi den!"
        } else {
            "${p.mascot.emoji} 80% of today's mobile data used" to
                "${fmt.format(s.todayUsed)} of your ${fmt.format(s.settings.dailyBytes)} daily limit. ${p.mascotName} is keeping watch."
        }
    }

    @SuppressLint("MissingPermission") // areNotificationsEnabled() is checked first
    private fun notify(context: Context, id: Int, text: Pair<String, String>) {
        ensureChannel(context)
        val prefs = com.pawbytes.tracker.data.Prefs(context)
        val color = CoatColors.swatch(context, prefs.coat, CoatColors.isDark(context, prefs.themeMode)).primary
        val open = PendingIntent.getActivity(
            context,
            2,
            Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val n = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_paw)
            .setColor(color)
            .setContentTitle(text.first)
            .setContentText(text.second)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text.second))
            .setContentIntent(open)
            .setAutoCancel(true)
            .setCategory(NotificationCompat.CATEGORY_STATUS)
            .build()
        NotificationManagerCompat.from(context).notify(id, n)
    }

    fun ensureChannel(context: Context) {
        val nm = context.getSystemService(NotificationManager::class.java) ?: return
        if (nm.getNotificationChannel(CHANNEL_ID) != null) return
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_ID, "Data plan alerts", NotificationManager.IMPORTANCE_DEFAULT).apply {
                description = "When mobile data passes 80% or 100% of your plan or daily limit"
            },
        )
    }

    private const val NOTIFY_CYCLE = 101
    private const val NOTIFY_DAILY = 102
}
