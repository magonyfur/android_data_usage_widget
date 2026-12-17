package com.pawbytes.tracker.tracking

import com.pawbytes.tracker.data.NetId
import com.pawbytes.tracker.data.NetType
import com.pawbytes.tracker.data.Traffic
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneId

class SampleMathTest {
    private val utc = ZoneId.of("UTC")
    private val india = ZoneId.of("Asia/Kolkata") // UTC+5:30, hours don't line up with UTC
    private val home = NetId(NetType.WIFI, "Home", "Home")
    private val cafe = NetId(NetType.WIFI, "Cafe", "Cafe")
    private val carrier = NetId(NetType.MOBILE, "310260", "T-Paws")
    private val h = SampleMath.HOUR_MS

    private fun at(zone: ZoneId, y: Int, mo: Int, d: Int, hh: Int, mm: Int = 0) =
        LocalDateTime.of(y, mo, d, hh, mm).atZone(zone).toInstant().toEpochMilli()

    private fun state(time: Long, c: Counters, wifi: NetId? = home, boot: Long = 5) =
        SamplerState(time, boot, c, wifi, carrier, onMobile = wifi == null)

    private fun input(time: Long, c: Counters, wifi: NetId? = home, boot: Long = 5, bootTime: Long = 0) =
        SampleInput(time, boot, bootTime, c, wifi, carrier, onMobile = wifi == null)

    private fun sum(rows: List<UsageRow>, type: NetType) =
        rows.filter { it.net.type == type }.fold(Traffic.ZERO) { a, r -> a + r.traffic }

    @Test
    fun firstSampleOnlyRemembersState() {
        val r = SampleMath.process(null, input(1000, Counters(10, 10, 0, 0)), utc)
        assertTrue(r.rows.isEmpty())
        assertEquals(1000, r.newState.time)
    }

    @Test
    fun splitsWifiAndMobileWithinOneHour() {
        val t0 = at(utc, 2026, 12, 17, 10, 5)
        val t1 = at(utc, 2026, 12, 17, 10, 20)
        val prev = state(t0, Counters(1_000, 500, 200, 100))
        val r = SampleMath.process(prev, input(t1, Counters(6_000, 1_500, 1_200, 300)), utc)
        // total grew 5000/1000, mobile 1000/200 -> wifi 4000/800
        assertEquals(Traffic(4_000, 800), sum(r.rows, NetType.WIFI))
        assertEquals(Traffic(1_000, 200), sum(r.rows, NetType.MOBILE))
        assertTrue(r.rows.all { it.hourStart == at(utc, 2026, 12, 17, 10) })
        assertEquals("Home", r.rows.first { it.net.type == NetType.WIFI }.net.key)
        assertEquals("310260", r.rows.first { it.net.type == NetType.MOBILE }.net.key)
    }

    @Test
    fun wifiBytesGoToThePreviousNetwork() {
        val t0 = at(utc, 2026, 12, 17, 9)
        val prev = state(t0, Counters(0, 0, 0, 0), wifi = home)
        // Now connected to the cafe, but the bytes since t0 were used at home.
        val r = SampleMath.process(prev, input(t0 + 60_000, Counters(5_000, 0, 0, 0), wifi = cafe), utc)
        assertEquals("Home", r.rows.single().net.key)
        assertEquals(cafe, r.newState.wifi)
    }

    @Test
    fun spreadsAcrossHoursProportionally() {
        val t0 = at(utc, 2026, 12, 17, 9, 30)
        val t1 = at(utc, 2026, 12, 17, 11, 30) // 30 min in hour 9, 60 in 10, 30 in 11
        val prev = state(t0, Counters(0, 0, 0, 0))
        val r = SampleMath.process(prev, input(t1, Counters(4_000, 0, 0, 0)), utc)
        val byHour = r.rows.associate { it.hourStart to it.traffic.rx }
        assertEquals(1_000L, byHour[at(utc, 2026, 12, 17, 9)])
        assertEquals(2_000L, byHour[at(utc, 2026, 12, 17, 10)])
        assertEquals(1_000L, byHour[at(utc, 2026, 12, 17, 11)])
    }

    @Test
    fun splitPreservesEveryByte() {
        val start = at(utc, 2026, 12, 17, 0, 7)
        val end = start + 7 * h + 1_234_567
        val t = Traffic(987_654_321, 123_456_789)
        val parts = SampleMath.splitAcrossHours(start, end, t, utc)
        assertEquals(t, parts.fold(Traffic.ZERO) { a, p -> a + p.second })
        assertEquals(8, parts.size)
    }

    @Test
    fun usesLocalHoursInHalfHourTimezones() {
        // 10:00-11:00 India time is 04:30-05:30 UTC; the bucket must start at local 10:00.
        val t0 = at(india, 2026, 12, 17, 10, 10)
        val t1 = at(india, 2026, 12, 17, 10, 50)
        val r = SampleMath.process(state(t0, Counters(0, 0, 0, 0)), input(t1, Counters(100, 0, 0, 0)), india)
        assertEquals(at(india, 2026, 12, 17, 10), r.rows.single().hourStart)
    }

    @Test
    fun rebootCountsTrafficSinceBoot() {
        val t0 = at(utc, 2026, 12, 17, 8)
        val boot = at(utc, 2026, 12, 17, 9, 0)
        val t1 = at(utc, 2026, 12, 17, 9, 30)
        val prev = state(t0, Counters(9_000_000, 1_000_000, 0, 0), boot = 5)
        // Counters restarted from zero after the reboot.
        val r = SampleMath.process(prev, input(t1, Counters(3_000, 1_000, 0, 0), boot = 6, bootTime = boot), utc)
        assertEquals(Traffic(3_000, 1_000), sum(r.rows, NetType.WIFI))
        // Spread from boot time, not from the old sample.
        assertTrue(r.rows.all { it.hourStart == at(utc, 2026, 12, 17, 9) })
    }

    @Test
    fun counterDropWithoutBootIdIsTreatedAsReset() {
        val t0 = at(utc, 2026, 12, 17, 8)
        val prev = state(t0, Counters(9_000, 9_000, 0, 0), boot = -1)
        val r = SampleMath.process(prev, input(t0 + h / 2, Counters(100, 50, 0, 0), boot = -1), utc)
        assertEquals(Traffic(100, 50), sum(r.rows, NetType.WIFI))
    }

    @Test
    fun noWifiMeansOtherBucket() {
        val t0 = at(utc, 2026, 12, 17, 8)
        val prev = state(t0, Counters(0, 0, 0, 0), wifi = null)
        val r = SampleMath.process(prev, input(t0 + 1_000, Counters(700, 0, 500, 0), wifi = null), utc)
        assertEquals(Traffic(500, 0), sum(r.rows, NetType.MOBILE))
        assertEquals(Traffic(200, 0), sum(r.rows, NetType.OTHER))
    }

    @Test
    fun withoutMobileCountersMobileConnectionGetsEverything() {
        val t0 = at(utc, 2026, 12, 17, 8)
        val prev = state(t0, Counters(0, 0, 0, 0), wifi = null)
        val inp = input(t0 + 1_000, Counters(700, 70, 0, 0), wifi = null).copy(mobileCountersSupported = false)
        val r = SampleMath.process(prev, inp, utc)
        assertEquals(Traffic(700, 70), sum(r.rows, NetType.MOBILE))
        assertEquals(Traffic.ZERO, sum(r.rows, NetType.WIFI))
    }

    @Test
    fun clockGoingBackwardsStillCounts() {
        val t0 = at(utc, 2026, 12, 17, 8)
        val prev = state(t0, Counters(0, 0, 0, 0))
        val r = SampleMath.process(prev, input(t0 - 10 * 60_000, Counters(10, 0, 0, 0)), utc)
        assertEquals(Traffic(10, 0), sum(r.rows, NetType.WIFI))
    }

    @Test
    fun hugeGapsAreCapped() {
        val t0 = at(utc, 2025, 1, 1, 0)
        val t1 = at(utc, 2026, 12, 17, 0)
        val r = SampleMath.process(state(t0, Counters(0, 0, 0, 0)), input(t1, Counters(1_000_000, 0, 0, 0)), utc)
        assertTrue(r.rows.size <= 31 * 24 + 1)
        assertEquals(1_000_000L, sum(r.rows, NetType.WIFI).rx)
    }

    @Test
    fun counterDeltaHandlesResets() {
        assertEquals(5, SampleMath.counterDelta(10, 15))
        assertEquals(3, SampleMath.counterDelta(10, 3))
        assertEquals(0, SampleMath.counterDelta(10, -1))
    }
}
