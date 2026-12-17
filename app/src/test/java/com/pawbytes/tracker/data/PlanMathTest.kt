package com.pawbytes.tracker.data

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class PlanMathTest {
    private fun d(s: String) = LocalDate.parse(s)

    @Test
    fun cycleStartsOnResetDayOfThisMonth() {
        assertEquals(d("2026-12-05"), PlanMath.cycleStart(d("2026-12-17"), 5))
        assertEquals(d("2026-12-17"), PlanMath.cycleStart(d("2026-12-17"), 17))
    }

    @Test
    fun beforeResetDayBelongsToPreviousCycle() {
        assertEquals(d("2026-11-20"), PlanMath.cycleStart(d("2026-12-17"), 20))
        // Across a year boundary.
        assertEquals(d("2025-12-15"), PlanMath.cycleStart(d("2026-01-03"), 15))
    }

    @Test
    fun shortMonthsResetOnTheirLastDay() {
        // Day 31 in February -> 28th (2026 isn't a leap year).
        assertEquals(d("2026-02-28"), PlanMath.cycleStart(d("2026-03-10"), 31))
        assertEquals(d("2026-03-31"), PlanMath.nextCycleStart(d("2026-02-28"), 31))
        assertEquals(d("2028-02-29"), PlanMath.cycleStart(d("2028-03-01"), 30))
        assertEquals(d("2026-04-30"), PlanMath.cycleStart(d("2026-05-01"), 31))
    }

    @Test
    fun nextCycleAndDaysLeft() {
        val start = PlanMath.cycleStart(d("2026-12-17"), 1)
        val end = PlanMath.nextCycleStart(start, 1)
        assertEquals(d("2027-01-01"), end)
        // 17th..31st inclusive.
        assertEquals(15, PlanMath.daysLeft(d("2026-12-17"), end))
        assertEquals(1, PlanMath.daysLeft(d("2026-12-31"), end))
    }

    @Test
    fun alertLevels() {
        assertEquals(0, PlanMath.alertLevel(0.79f))
        assertEquals(80, PlanMath.alertLevel(0.8f))
        assertEquals(80, PlanMath.alertLevel(0.99f))
        assertEquals(100, PlanMath.alertLevel(1f))
        assertEquals(100, PlanMath.alertLevel(3f))
    }

    @Test
    fun dailyBudgetSpreadsWhatIsLeftIncludingToday() {
        val settings = PlanSettings(cycleBytes = 10_000, cycleDay = 1, dailyBytes = 0, alerts = true)
        // 4000 used before today, 500 today, 6 days left including today: (10000 - 4000) / 6.
        val status = PlanStatus(settings, d("2026-12-01"), d("2027-01-01"), cycleUsed = 4_500, todayUsed = 500, daysLeft = 6)
        assertEquals(1_000L, status.dailyBudget)
        assertEquals(5_500L, status.cycleLeft)
        assertEquals(0.45f, status.cycleFraction, 1e-6f)
    }

    @Test
    fun overspentPlanHasNoBudgetLeft() {
        val settings = PlanSettings(cycleBytes = 1_000, cycleDay = 1, dailyBytes = 100, alerts = true)
        val status = PlanStatus(settings, d("2026-12-01"), d("2027-01-01"), cycleUsed = 1_500, todayUsed = 200, daysLeft = 3)
        assertEquals(0L, status.dailyBudget)
        assertEquals(0L, status.cycleLeft)
        assertEquals(2f, status.dailyFraction, 1e-6f)
    }
}
