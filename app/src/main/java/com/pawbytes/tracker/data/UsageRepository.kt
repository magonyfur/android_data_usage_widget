package com.pawbytes.tracker.data

import android.content.Context
import com.pawbytes.tracker.util.Csv
import com.pawbytes.tracker.util.Dates
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

/**
 * One place to ask "how much data was used?". Wi-Fi and mobile totals come from Android's own
 * accounting when Usage access is granted, otherwise from the sniffer. Per-network numbers always
 * come from the sniffer, because Android doesn't share them with apps.
 */
class UsageRepository(context: Context) {
    private val app = context.applicationContext
    private val db = UsageDb.get(app)
    private val system = SystemStatsSource(app)
    private val apps = AppUsageSource(app)
    val prefs = Prefs(app)

    fun source(): DataSource = when (prefs.sourcePref) {
        SourcePref.SNIFFER -> DataSource.SNIFFER
        SourcePref.AUTO, SourcePref.SYSTEM -> if (system.hasAccess()) DataSource.SYSTEM else DataSource.SNIFFER
    }

    /** Hour-by-hour Wi-Fi and mobile usage for one local day. */
    suspend fun day(date: LocalDate, zone: ZoneId = ZoneId.systemDefault()): DaySummary = withContext(Dispatchers.IO) {
        val dayStart = date.atStartOfDay(zone)
        val dayEnd = date.plusDays(1).atStartOfDay(zone)
        val startMs = dayStart.toInstant().toEpochMilli()
        val endMs = dayEnd.toInstant().toEpochMilli()
        val now = System.currentTimeMillis()
        val src = source()
        val sniffed = db.hourlyByType(startMs, endMs)

        val hours = ArrayList<HourUsage>(25)
        var z: ZonedDateTime = dayStart
        while (z.isBefore(dayEnd)) {
            val hs = z.toInstant().toEpochMilli()
            val he = minOf(z.plusHours(1).toInstant().toEpochMilli(), endMs)
            val cell = sniffed[hs].orEmpty()
            val wifi = pick(src, NetType.WIFI, hs, he, now) ?: cell[NetType.WIFI] ?: Traffic.ZERO
            val mobile = pick(src, NetType.MOBILE, hs, he, now) ?: cell[NetType.MOBILE] ?: Traffic.ZERO
            hours += HourUsage(hs, z.hour, wifi, mobile)
            z = z.plusHours(1)
        }
        DaySummary(
            dayStart = startMs,
            hours = hours,
            wifi = hours.fold(Traffic.ZERO) { acc, h -> acc + h.wifi },
            mobile = hours.fold(Traffic.ZERO) { acc, h -> acc + h.mobile },
            source = src,
        )
    }

    /** Daily totals for the last [count] days, oldest first, ending with today. */
    suspend fun recentDays(count: Int, zone: ZoneId = ZoneId.systemDefault()): List<DayUsage> = withContext(Dispatchers.IO) {
        val today = LocalDate.now(zone)
        val first = today.minusDays((count - 1).toLong())
        val from = first.atStartOfDay(zone).toInstant().toEpochMilli()
        val to = today.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
        val now = System.currentTimeMillis()
        val src = source()

        val sniffedByDay = HashMap<LocalDate, MutableMap<NetType, Traffic>>()
        db.hourlyByType(from, to).forEach { (hour, byType) ->
            val d = Instant.ofEpochMilli(hour).atZone(zone).toLocalDate()
            val m = sniffedByDay.getOrPut(d) { HashMap() }
            byType.forEach { (type, t) -> m[type] = (m[type] ?: Traffic.ZERO) + t }
        }

        (0 until count).map { i ->
            val d = first.plusDays(i.toLong())
            val ds = d.atStartOfDay(zone).toInstant().toEpochMilli()
            val de = d.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
            val cell = sniffedByDay[d].orEmpty()
            DayUsage(
                dayStart = ds,
                wifi = pick(src, NetType.WIFI, ds, de, now) ?: cell[NetType.WIFI] ?: Traffic.ZERO,
                mobile = pick(src, NetType.MOBILE, ds, de, now) ?: cell[NetType.MOBILE] ?: Traffic.ZERO,
            )
        }
    }

    /** System number for a slot, ZERO for the future, or null to fall back to the sniffer. */
    private fun pick(src: DataSource, type: NetType, start: Long, end: Long, now: Long): Traffic? {
        if (src != DataSource.SYSTEM || !system.canQuery(type)) return null
        if (start >= now) return Traffic.ZERO
        return system.query(type, start, minOf(end, now))
    }

    /** Per-network usage (Wi-Fi SSIDs, carriers, other) for [range], with nicknames applied. */
    suspend fun networks(range: UsageRange, zone: ZoneId = ZoneId.systemDefault()): List<NetworkUsage> =
        withContext(Dispatchers.IO) {
            val (from, to) = bounds(range, zone)
            val nicks = db.nicknames()
            db.networkTotals(from, to).map { n ->
                val nick = nicks[n.id.type to n.id.key]
                if (nick == null) n else n.copy(id = n.id.copy(name = nick), originalName = n.id.name)
            }
        }

    /** [id] with its nickname as the name, if it has one. */
    suspend fun named(id: NetId?): NetId? = withContext(Dispatchers.IO) {
        id?.let { db.nicknames()[it.type to it.key]?.let { nick -> it.copy(name = nick) } ?: it }
    }

    suspend fun setNickname(id: NetId, nickname: String?) = withContext(Dispatchers.IO) {
        db.setNickname(id.type, id.key, nickname)
    }

    fun planSettings() = PlanSettings(
        cycleBytes = prefs.planBytes,
        cycleDay = prefs.planCycleDay,
        dailyBytes = prefs.dailyLimitBytes,
        alerts = prefs.planAlerts,
    )

    /** Mobile data used in the current billing cycle and today, or null when no plan is set. */
    suspend fun planStatus(zone: ZoneId = ZoneId.systemDefault()): PlanStatus? = withContext(Dispatchers.IO) {
        val settings = planSettings()
        if (!settings.enabled) return@withContext null
        val today = LocalDate.now(zone)
        val start = PlanMath.cycleStart(today, settings.cycleDay)
        val end = PlanMath.nextCycleStart(start, settings.cycleDay)
        val now = System.currentTimeMillis()
        val startMs = start.atStartOfDay(zone).toInstant().toEpochMilli()
        val todayMs = today.atStartOfDay(zone).toInstant().toEpochMilli()
        PlanStatus(
            settings = settings,
            cycleStart = start,
            cycleEnd = end,
            cycleUsed = mobileBetween(startMs, now),
            todayUsed = mobileBetween(todayMs, now),
            daysLeft = PlanMath.daysLeft(today, end),
        )
    }

    private fun mobileBetween(from: Long, to: Long): Long {
        val src = source()
        val sys = if (src == DataSource.SYSTEM && system.canQuery(NetType.MOBILE)) system.query(NetType.MOBILE, from, to) else null
        return (sys ?: db.totalOf(NetType.MOBILE, from, to)).total
    }

    fun hasAppAccess(): Boolean = apps.hasAccess()

    /** Per-app usage for [range], biggest first; null without Usage access. */
    suspend fun appUsage(range: UsageRange, zone: ZoneId = ZoneId.systemDefault()): List<AppUsage>? =
        withContext(Dispatchers.IO) {
            val (from, _) = bounds(range, zone)
            // "All time" asks Android for everything it still has (usually a few months).
            apps.query(if (range == UsageRange.ALL) 0L else from, System.currentTimeMillis())
        }

    /** Daily totals as CSV, oldest day first. */
    suspend fun dailyCsv(days: Int): String = withContext(Dispatchers.IO) {
        val rows = recentDays(days).map { d ->
            listOf(
                Dates.localDate(d.dayStart).toString(),
                d.wifi.rx, d.wifi.tx, d.wifi.total,
                d.mobile.rx, d.mobile.tx, d.mobile.total,
            )
        }
        Csv.build(
            listOf("date", "wifi_rx_bytes", "wifi_tx_bytes", "wifi_total_bytes", "mobile_rx_bytes", "mobile_tx_bytes", "mobile_total_bytes"),
            rows,
        )
    }

    /** Every hour the sniffer recorded, per network, as CSV. */
    suspend fun networkCsv(zone: ZoneId = ZoneId.systemDefault()): String = withContext(Dispatchers.IO) {
        val nicks = db.nicknames()
        val rows = ArrayList<List<Any>>()
        db.forEachRow { hour, type, key, name, t ->
            rows += listOf(
                Instant.ofEpochMilli(hour).atZone(zone).toLocalDateTime().toString(),
                type.name.lowercase(),
                nicks[type to key] ?: name,
                t.rx, t.tx, t.total,
            )
        }
        Csv.build(listOf("hour_start", "type", "network", "rx_bytes", "tx_bytes", "total_bytes"), rows)
    }

    /** Daily bytes of one network over the last [days] days, oldest first. */
    suspend fun networkDaily(id: NetId, days: Int, zone: ZoneId = ZoneId.systemDefault()): List<DayTraffic> =
        withContext(Dispatchers.IO) {
            val today = LocalDate.now(zone)
            val first = today.minusDays((days - 1).toLong())
            val from = first.atStartOfDay(zone).toInstant().toEpochMilli()
            val to = today.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
            val byDay = HashMap<LocalDate, Traffic>()
            db.networkHourly(id.type, id.key, from, to).forEach { (hour, t) ->
                val d = Instant.ofEpochMilli(hour).atZone(zone).toLocalDate()
                byDay[d] = (byDay[d] ?: Traffic.ZERO) + t
            }
            (0 until days).map { i ->
                val d = first.plusDays(i.toLong())
                DayTraffic(d.atStartOfDay(zone).toInstant().toEpochMilli(), byDay[d] ?: Traffic.ZERO)
            }
        }

    /** Hour-by-hour bytes of one network on one day. */
    suspend fun networkHours(id: NetId, date: LocalDate, zone: ZoneId = ZoneId.systemDefault()): Map<Long, Traffic> =
        withContext(Dispatchers.IO) {
            val from = date.atStartOfDay(zone).toInstant().toEpochMilli()
            val to = date.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
            db.networkHourly(id.type, id.key, from, to)
        }

    suspend fun trackingSince(): Long? = withContext(Dispatchers.IO) { db.firstRecordedHour() }

    suspend fun clearSniffedData() = withContext(Dispatchers.IO) { db.clearUsage() }

    private fun bounds(range: UsageRange, zone: ZoneId): Pair<Long, Long> {
        val today = LocalDate.now(zone)
        val to = today.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
        val from = range.days?.let { today.minusDays((it - 1).toLong()).atStartOfDay(zone).toInstant().toEpochMilli() } ?: 0L
        return from to to
    }
}
