package com.pawbytes.tracker.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.os.Build
import android.os.Bundle
import android.util.Log
import android.util.SizeF
import android.view.View
import android.widget.RemoteViews
import com.pawbytes.tracker.R
import com.pawbytes.tracker.data.DaySummary
import com.pawbytes.tracker.data.UsageRepository
import com.pawbytes.tracker.tracking.NetworkInspector
import com.pawbytes.tracker.tracking.NetworkNow
import com.pawbytes.tracker.tracking.TrackingScheduler
import com.pawbytes.tracker.tracking.TrafficSampler
import com.pawbytes.tracker.ui.MainActivity
import com.pawbytes.tracker.util.Dates
import com.pawbytes.tracker.util.Mascot
import com.pawbytes.tracker.util.SizeFormatter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.time.LocalDate
import kotlin.math.roundToInt

/** The home-screen widget. All drawing lives in [WidgetUpdater]. */
class PawWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        val app = context.applicationContext
        async {
            TrafficSampler.sample(app, "widget-update")
            WidgetUpdater.update(app, appWidgetIds)
        }
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle,
    ) {
        val app = context.applicationContext
        async { WidgetUpdater.update(app, intArrayOf(appWidgetId)) }
    }

    override fun onEnabled(context: Context) {
        TrackingScheduler.ensureRunning(context.applicationContext)
    }

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == WidgetUpdater.ACTION_REFRESH) {
            val app = context.applicationContext
            async {
                TrafficSampler.sample(app, "widget-refresh")
                WidgetUpdater.updateAll(app)
            }
            return
        }
        super.onReceive(context, intent)
    }

    private fun async(block: suspend () -> Unit) {
        val pending = goAsync()
        TrackingScheduler.receiverScope.launch {
            try {
                withTimeoutOrNull(9_000) { block() }
            } finally {
                pending.finish()
            }
        }
    }
}

object WidgetUpdater {
    const val ACTION_REFRESH = "com.pawbytes.tracker.widget.REFRESH"
    private const val TAG = "PawWidget"

    /** Breakpoints (dp) between the four layouts. */
    private const val WIDE_DP = 200f
    private const val TALL_DP = 110f

    private enum class Kind(val layout: Int) {
        SMALL(R.layout.widget_small),
        ROW(R.layout.widget_row),
        TALL(R.layout.widget_tall),
        FULL(R.layout.widget_full),
    }

    private class Data(
        val day: DaySummary?,
        val net: NetworkNow?,
        val mascot: Mascot,
        val name: String,
        val fmt: SizeFormatter,
        val now: Long,
    )

    suspend fun updateAll(context: Context) = withContext(Dispatchers.Default) {
        val mgr = AppWidgetManager.getInstance(context) ?: return@withContext
        val ids = mgr.getAppWidgetIds(ComponentName(context, PawWidgetProvider::class.java))
        if (ids.isNotEmpty()) update(context, ids)
    }

    suspend fun update(context: Context, ids: IntArray) = withContext(Dispatchers.Default) {
        val mgr = AppWidgetManager.getInstance(context) ?: return@withContext
        val data = load(context)
        for (id in ids) {
            try {
                mgr.updateAppWidget(id, build(context, mgr.getAppWidgetOptions(id), data))
            } catch (e: Exception) {
                Log.w(TAG, "Couldn't update widget $id", e)
            }
        }
    }

    private suspend fun load(context: Context): Data {
        val repo = UsageRepository(context)
        val prefs = repo.prefs
        val day = try {
            repo.day(LocalDate.now())
        } catch (e: Exception) {
            Log.w(TAG, "Couldn't load today's usage", e)
            null
        }
        val net = try {
            NetworkInspector.inspect(context, prefs)
        } catch (e: Exception) {
            null
        }
        return Data(
            day = day,
            net = net,
            mascot = prefs.mascot,
            name = prefs.mascotName,
            fmt = SizeFormatter(prefs.unitBase, prefs.useGbForLarge),
            now = System.currentTimeMillis(),
        )
    }

    private fun build(context: Context, options: Bundle, data: Data): RemoteViews {
        val density = context.resources.displayMetrics.density
        val maxW = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH).takeIf { it > 0 } ?: 300
        val maxH = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT).takeIf { it > 0 } ?: 150

        // One bitmap shared by every layout that shows a chart, so it's only sent once.
        val chartWdp = (maxW - 24).coerceAtLeast(100)
        val chartHdp = (maxH - 100).coerceIn(28, 160)
        val scale = minOf(density, 640f / chartWdp, 180f / chartHdp).coerceAtLeast(1f)
        val chart = chartBitmap(context, data, (chartWdp * scale).roundToInt(), (chartHdp * scale).roundToInt())

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            return RemoteViews(
                mapOf(
                    SizeF(40f, 40f) to views(context, Kind.SMALL, data, chart),
                    SizeF(WIDE_DP, 40f) to views(context, Kind.ROW, data, chart),
                    SizeF(40f, TALL_DP) to views(context, Kind.TALL, data, chart),
                    SizeF(WIDE_DP, TALL_DP) to views(context, Kind.FULL, data, chart),
                ),
            )
        }
        // Older launchers: portrait uses min width / max height.
        val minW = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH).takeIf { it > 0 } ?: 250
        val kind = when {
            minW >= WIDE_DP && maxH >= TALL_DP -> Kind.FULL
            minW >= WIDE_DP -> Kind.ROW
            maxH >= TALL_DP -> Kind.TALL
            else -> Kind.SMALL
        }
        return views(context, kind, data, chart)
    }

    private fun chartBitmap(context: Context, data: Data, w: Int, h: Int): Bitmap? {
        val hours = data.day?.hours ?: return null
        return WidgetChart.render(
            hours = hours,
            now = data.now,
            widthPx = w,
            heightPx = h,
            colors = WidgetChart.Colors(
                wifi = context.getColor(R.color.widget_wifi),
                mobile = context.getColor(R.color.widget_mobile),
                empty = context.getColor(R.color.widget_chart_empty),
            ),
        )
    }

    private fun views(context: Context, kind: Kind, data: Data, chart: Bitmap?): RemoteViews {
        val rv = RemoteViews(context.packageName, kind.layout)
        val day = data.day
        val wifi = day?.wifi?.total
        val mobile = day?.mobile?.total
        rv.setTextViewText(R.id.wifi_value, wifi?.let { data.fmt.format(it) } ?: context.getString(R.string.placeholder_mb))
        rv.setTextViewText(R.id.mobile_value, mobile?.let { data.fmt.format(it) } ?: context.getString(R.string.placeholder_mb))
        rv.setTextViewText(R.id.emoji, data.mascot.emoji)
        rv.setContentDescription(
            android.R.id.background,
            "${context.getString(R.string.app_name)}: Wi-Fi ${wifi?.let { data.fmt.format(it) } ?: "unknown"}, " +
                "mobile ${mobile?.let { data.fmt.format(it) } ?: "unknown"} today",
        )

        when (kind) {
            Kind.FULL -> {
                rv.setTextViewText(R.id.title, "${data.name}'s sniff report")
                rv.setTextViewText(R.id.updated, Dates.time(data.now))
                rv.setTextViewText(R.id.footer, footer(data))
            }
            Kind.TALL -> rv.setTextViewText(R.id.title, "Today")
            else -> Unit
        }
        if (kind == Kind.FULL || kind == Kind.TALL) {
            if (chart != null) {
                rv.setImageViewBitmap(R.id.chart, chart)
                rv.setViewVisibility(R.id.chart, View.VISIBLE)
            } else {
                rv.setViewVisibility(R.id.chart, View.INVISIBLE)
            }
        }

        val open = PendingIntent.getActivity(
            context,
            0,
            Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        rv.setOnClickPendingIntent(android.R.id.background, open)
        if (kind != Kind.SMALL) {
            val refresh = PendingIntent.getBroadcast(
                context,
                1,
                Intent(context, PawWidgetProvider::class.java).setAction(ACTION_REFRESH),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            rv.setOnClickPendingIntent(R.id.refresh, refresh)
        }
        return rv
    }

    private fun footer(data: Data): String {
        val net = data.net
        val where = when {
            net?.wifi != null -> net.wifi.name
            net?.onMobile == true -> net.carrier?.name ?: "Mobile data"
            else -> "Offline"
        }
        val thisHour = data.day?.hours?.lastOrNull { it.hourStart <= data.now }
        val hourText = thisHour?.let { " · this hour ${data.fmt.format(it.wifi.total + it.mobile.total)}" } ?: ""
        return "🐾 $where$hourText"
    }
}
