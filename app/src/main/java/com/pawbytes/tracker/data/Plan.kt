package com.pawbytes.tracker.data

import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.ChronoUnit

/** A mobile data plan: an allowance per billing cycle and/or per day. */
data class PlanSettings(
    /** Bytes per cycle; 0 = no monthly plan. */
    val cycleBytes: Long,
    /** 1–31; months that are too short reset on their last day. */
    val cycleDay: Int,
    /** Bytes per day; 0 = no daily limit. */
    val dailyBytes: Long,
    val alerts: Boolean,
) {
    val hasCycle: Boolean get() = cycleBytes > 0
    val hasDaily: Boolean get() = dailyBytes > 0
    val enabled: Boolean get() = hasCycle || hasDaily
}

/** Where the plan stands right now. */
data class PlanStatus(
    val settings: PlanSettings,
    /** First day of the current cycle. */
    val cycleStart: LocalDate,
    /** First day of the next cycle (exclusive end). */
    val cycleEnd: LocalDate,
    val cycleUsed: Long,
    val todayUsed: Long,
    /** Days left in the cycle, today included. */
    val daysLeft: Int,
) {
    val cycleFraction: Float get() = if (settings.hasCycle) cycleUsed.toFloat() / settings.cycleBytes else 0f
    val dailyFraction: Float get() = if (settings.hasDaily) todayUsed.toFloat() / settings.dailyBytes else 0f
    val cycleLeft: Long get() = (settings.cycleBytes - cycleUsed).coerceAtLeast(0)

    /**
     * How much can be used per day for the rest of the cycle without running out, counting
     * from the start of today (so today's usage so far is part of today's share).
     */
    val dailyBudget: Long
        get() = if (!settings.hasCycle) 0 else ((settings.cycleBytes - (cycleUsed - todayUsed)).coerceAtLeast(0) / daysLeft.coerceAtLeast(1))
}

object PlanMath {
    /** The plan's reset day within [month], clamped to the month's length. */
    private fun resetDay(month: YearMonth, cycleDay: Int): LocalDate = month.atDay(cycleDay.coerceIn(1, 31).coerceAtMost(month.lengthOfMonth()))

    /** First day of the billing cycle that contains [date]. */
    fun cycleStart(date: LocalDate, cycleDay: Int): LocalDate {
        val month = YearMonth.from(date)
        val thisMonth = resetDay(month, cycleDay)
        return if (date.isBefore(thisMonth)) resetDay(month.minusMonths(1), cycleDay) else thisMonth
    }

    /** First day of the cycle after the one starting at [start]. */
    fun nextCycleStart(start: LocalDate, cycleDay: Int): LocalDate = resetDay(YearMonth.from(start).plusMonths(1), cycleDay)

    fun daysLeft(today: LocalDate, cycleEnd: LocalDate): Int = ChronoUnit.DAYS.between(today, cycleEnd).toInt().coerceAtLeast(1)

    /** Alert level reached by [fraction]: 0, 80 or 100 (percent). */
    fun alertLevel(fraction: Float): Int = when {
        fraction >= 1f -> 100
        fraction >= 0.8f -> 80
        else -> 0
    }
}
