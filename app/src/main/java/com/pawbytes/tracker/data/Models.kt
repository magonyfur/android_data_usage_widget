package com.pawbytes.tracker.data

/** What kind of network some bytes travelled over. [code] is what gets stored in the database. */
enum class NetType(val code: Int) {
    WIFI(1),
    MOBILE(2),
    OTHER(3);

    companion object {
        fun of(code: Int): NetType = entries.firstOrNull { it.code == code } ?: OTHER
    }
}

/** Downloaded ([rx]) and uploaded ([tx]) bytes. */
data class Traffic(val rx: Long = 0L, val tx: Long = 0L) {
    val total: Long get() = rx + tx

    operator fun plus(other: Traffic) = Traffic(rx + other.rx, tx + other.tx)

    companion object {
        val ZERO = Traffic()
    }
}

/** A specific network: a Wi-Fi SSID, a mobile carrier, or the "other" bucket. */
data class NetId(val type: NetType, val key: String, val name: String)

/** Identifies a network regardless of its (nick)name. */
val NetId.ref: String get() = "${type.code}:$key"

/** Usage within one local clock hour. */
data class HourUsage(val hourStart: Long, val hourOfDay: Int, val wifi: Traffic, val mobile: Traffic)

/** Usage within one local calendar day. */
data class DayUsage(val dayStart: Long, val wifi: Traffic, val mobile: Traffic)

/** Usage of one network over some time range. */
data class NetworkUsage(
    val id: NetId,
    val traffic: Traffic,
    val firstSeen: Long,
    val lastSeen: Long,
    /** The network's real name when [id] carries a nickname, else null. */
    val originalName: String? = null,
)

/** Where the Wi-Fi / mobile totals came from. */
enum class DataSource {
    /** Android's own accounting (NetworkStatsManager, needs Usage access). */
    SYSTEM,

    /** PawBytes' built-in TrafficStats sampler. */
    SNIFFER,
}

/** Everything about one day: hourly bars plus totals. */
data class DaySummary(
    val dayStart: Long,
    val hours: List<HourUsage>,
    val wifi: Traffic,
    val mobile: Traffic,
    val source: DataSource,
)

/** One network's bytes on one day. */
data class DayTraffic(val dayStart: Long, val traffic: Traffic)

/** Time ranges offered on the Networks screen. */
enum class UsageRange(val label: String, val days: Int?) {
    TODAY("Today", 1),
    WEEK("7 days", 7),
    MONTH("30 days", 30),
    ALL("All time", null),
}
