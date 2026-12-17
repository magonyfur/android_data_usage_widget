package com.pawbytes.tracker.data

import android.content.Context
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

    /** Per-network usage (Wi-Fi SSIDs, carriers, other) for [range]. */
    suspend fun networks(range: UsageRange, zone: ZoneId = ZoneId.systemDefault()): List<NetworkUsage> =
        withContext(Dispatchers.IO) {
            val (from, to) = bounds(range, zone)
            db.networkTotals(from, to)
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
