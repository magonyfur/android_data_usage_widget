package com.pawbytes.tracker.util

import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

/** Turns byte counts into the "123.4 MB" style the app and widget show. */
class SizeFormatter(private val unitBase: Int = 1000, private val useGbForLarge: Boolean = false) {
    private val mb: Double = unitBase.toDouble() * unitBase
    private val symbols = DecimalFormatSymbols.getInstance(Locale.getDefault())
    private val twoDp = DecimalFormat("#,##0.00", symbols)
    private val oneDp = DecimalFormat("#,##0.0", symbols)
    private val zeroDp = DecimalFormat("#,##0", symbols)

    /** Number in megabytes, without the unit. */
    fun mbNumber(bytes: Long): String {
        val v = bytes / mb
        return when {
            bytes == 0L -> "0"
            v < 10 -> twoDp.format(v)
            v < 1000 -> oneDp.format(v)
            else -> zeroDp.format(v)
        }
    }

    /** "123.4 MB" (or "1.23 GB" when [useGbForLarge] is on and the value is big). */
    fun format(bytes: Long): String {
        val v = bytes / mb
        if (useGbForLarge && v >= 1000) return twoDp.format(v / unitBase) + " GB"
        return mbNumber(bytes) + " MB"
    }

    /** Transfer speed: "850 KB/s", "12.3 MB/s". */
    fun speed(bytesPerSecond: Long): String {
        val kb = bytesPerSecond.toDouble() / unitBase
        return when {
            bytesPerSecond <= 0 -> "0 KB/s"
            kb < 1000 -> zeroDp.format(kb.coerceAtLeast(1.0)) + " KB/s"
            else -> oneDp.format(kb / unitBase) + " MB/s"
        }
    }

    /** Megabytes as a plain number for text fields ("1500", "2.5"). */
    fun mbInput(bytes: Long): String {
        val v = bytes / mb
        return if (v == Math.floor(v)) v.toLong().toString() else "%.2f".format(Locale.ROOT, v).trimEnd('0').trimEnd('.')
    }

    /** Bytes for [megabytes] typed by the user. */
    fun bytesFromMb(megabytes: Double): Long = (megabytes * mb).toLong()

    /** Short form for chart labels: "12", "0.4", "1.2k". */
    fun compact(bytes: Long): String {
        val v = bytes / mb
        return when {
            v <= 0 -> "0"
            v < 1 -> oneDp.format(v)
            v < 1000 -> zeroDp.format(v)
            else -> oneDp.format(v / 1000) + "k"
        }
    }
}

object Dates {
    private val longDay = DateTimeFormatter.ofLocalizedDate(FormatStyle.FULL)
    private val time = DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT)
    private val medium = DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM)

    fun localDate(millis: Long, zone: ZoneId = ZoneId.systemDefault()): LocalDate =
        Instant.ofEpochMilli(millis).atZone(zone).toLocalDate()

    fun shortDay(millis: Long): String =
        localDate(millis).format(DateTimeFormatter.ofPattern("EEE d MMM", Locale.getDefault()))

    fun mediumDate(millis: Long): String = localDate(millis).format(medium)

    fun dayTitle(date: LocalDate, today: LocalDate = LocalDate.now()): String = when (date) {
        today -> "Today"
        today.minusDays(1) -> "Yesterday"
        else -> date.format(longDay)
    }

    fun time(millis: Long): String = Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).toLocalTime().format(time)

    fun hourLabel(hour: Int): String = "%02d:00".format(hour)

    fun hourRange(hour: Int): String = "%02d:00–%02d:00".format(hour, (hour + 1) % 24)
}
