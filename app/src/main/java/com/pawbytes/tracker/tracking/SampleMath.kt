package com.pawbytes.tracker.tracking

import com.pawbytes.tracker.data.NetId
import com.pawbytes.tracker.data.NetType
import com.pawbytes.tracker.data.Traffic
import java.time.Instant
import java.time.ZoneId
import java.time.temporal.ChronoUnit

/** Raw byte counters since boot, as reported by TrafficStats. */
data class Counters(
    val totalRx: Long,
    val totalTx: Long,
    val mobileRx: Long,
    val mobileTx: Long,
)

/** What the sampler remembers between two samples. */
data class SamplerState(
    val time: Long,
    val bootId: Long,
    val counters: Counters,
    /** Wi-Fi network connected when this sample was taken, if any. */
    val wifi: NetId?,
    /** Last known mobile carrier. */
    val carrier: NetId?,
    /** True if mobile data was the device's main connection when sampled. */
    val onMobile: Boolean,
)

/** One reading of the world, taken right now. */
data class SampleInput(
    val time: Long,
    val bootId: Long,
    /** Wall-clock time the device booted (now - elapsedRealtime). */
    val bootTime: Long,
    val counters: Counters,
    val wifi: NetId?,
    val carrier: NetId?,
    val onMobile: Boolean,
    /** False when the device doesn't report mobile counters separately. */
    val mobileCountersSupported: Boolean = true,
)

/** Bytes to add to one (hour, network) cell. */
data class UsageRow(val hourStart: Long, val net: NetId, val traffic: Traffic)

data class SampleResult(val rows: List<UsageRow>, val newState: SamplerState)

/**
 * Pure bookkeeping for the TrafficStats sampler, kept free of Android classes so it can be
 * unit-tested on the JVM.
 *
 * Every sample compares the byte counters with the previous sample. Mobile bytes are measured
 * directly; every other byte (total minus mobile) is credited to the Wi-Fi network that was
 * connected at the previous sample. The bytes are then spread over the clock hours between the
 * two samples in proportion to time.
 */
object SampleMath {
    const val HOUR_MS = 3_600_000L

    /** Never spread one delta over more than this; anything older is folded into this window. */
    const val MAX_SPREAD_MS = 31L * 24 * HOUR_MS

    val OTHER_NET = NetId(NetType.OTHER, "other", "Other (Ethernet, VPN, Bluetooth…)")
    val UNKNOWN_CARRIER = NetId(NetType.MOBILE, "mobile", "Mobile data")

    fun process(prev: SamplerState?, input: SampleInput, zone: ZoneId): SampleResult {
        val newState = SamplerState(
            time = input.time,
            bootId = input.bootId,
            counters = input.counters,
            wifi = input.wifi,
            carrier = input.carrier ?: prev?.carrier,
            onMobile = input.onMobile,
        )
        if (prev == null) return SampleResult(emptyList(), newState)

        val rebooted = (input.bootId >= 0 && prev.bootId >= 0 && input.bootId != prev.bootId) ||
            input.counters.totalRx < prev.counters.totalRx ||
            input.counters.totalTx < prev.counters.totalTx
        val base = if (rebooted) Counters(0, 0, 0, 0) else prev.counters

        val totalRx = counterDelta(base.totalRx, input.counters.totalRx)
        val totalTx = counterDelta(base.totalTx, input.counters.totalTx)
        val mobileRx: Long
        val mobileTx: Long
        if (input.mobileCountersSupported) {
            mobileRx = counterDelta(base.mobileRx, input.counters.mobileRx).coerceAtMost(totalRx)
            mobileTx = counterDelta(base.mobileTx, input.counters.mobileTx).coerceAtMost(totalTx)
        } else {
            mobileRx = 0
            mobileTx = 0
        }
        var mobile = Traffic(mobileRx, mobileTx)
        var nonMobile = Traffic(totalRx - mobileRx, totalTx - mobileTx)

        // Without separate mobile counters, decide by what the device was connected to.
        if (!input.mobileCountersSupported && prev.wifi == null && input.wifi == null &&
            (prev.onMobile || input.onMobile)
        ) {
            mobile = nonMobile
            nonMobile = Traffic.ZERO
        }

        val start = when {
            rebooted -> maxOf(prev.time, input.bootTime)
            else -> prev.time
        }.coerceAtLeast(input.time - MAX_SPREAD_MS)

        val rows = ArrayList<UsageRow>()
        if (mobile.total > 0) {
            val carrier = prev.carrier ?: input.carrier ?: UNKNOWN_CARRIER
            splitAcrossHours(start, input.time, mobile, zone).forEach { (hour, t) ->
                rows += UsageRow(hour, carrier, t)
            }
        }
        if (nonMobile.total > 0) {
            val net = prev.wifi ?: input.wifi ?: OTHER_NET
            splitAcrossHours(start, input.time, nonMobile, zone).forEach { (hour, t) ->
                rows += UsageRow(hour, net, t)
            }
        }
        return SampleResult(rows, newState)
    }

    /** Growth of a monotonic counter, treating a drop as a reset to zero. */
    fun counterDelta(previous: Long, current: Long): Long = when {
        current < 0 -> 0
        previous < 0 -> 0
        current >= previous -> current - previous
        else -> current
    }

    /** Start of the local clock hour containing [time]. */
    fun hourStart(time: Long, zone: ZoneId): Long =
        Instant.ofEpochMilli(time).atZone(zone).truncatedTo(ChronoUnit.HOURS).toInstant().toEpochMilli()

    /**
     * Spreads [traffic] over the local clock hours between [start] and [end] in proportion to how
     * much of the interval falls in each hour. The pieces always add up to exactly [traffic].
     */
    fun splitAcrossHours(start: Long, end: Long, traffic: Traffic, zone: ZoneId): List<Pair<Long, Traffic>> {
        if (end <= start) return listOf(hourStart(end, zone) to traffic)

        val segments = ArrayList<Pair<Long, Long>>() // hour start -> overlap in ms
        var t = start
        while (t < end) {
            val hs = hourStart(t, zone)
            val segEnd = minOf(hs + HOUR_MS, end)
            if (segments.isNotEmpty() && segments.last().first == hs) {
                // Can happen around DST changes; merge into the same bucket.
                val last = segments.removeAt(segments.lastIndex)
                segments += hs to (last.second + (segEnd - t))
            } else {
                segments += hs to (segEnd - t)
            }
            t = segEnd
        }

        val span = (end - start).toDouble()
        var remRx = traffic.rx
        var remTx = traffic.tx
        val out = ArrayList<Pair<Long, Traffic>>(segments.size)
        segments.forEachIndexed { i, (hs, ms) ->
            if (i == segments.lastIndex) {
                out += hs to Traffic(remRx, remTx)
            } else {
                val f = ms / span
                val rx = (traffic.rx * f).toLong().coerceIn(0, remRx)
                val tx = (traffic.tx * f).toLong().coerceIn(0, remTx)
                remRx -= rx
                remTx -= tx
                out += hs to Traffic(rx, tx)
            }
        }
        return out.filter { it.second.total > 0 }
    }
}
