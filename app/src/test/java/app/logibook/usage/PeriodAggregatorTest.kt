package app.logibook.usage

import app.logibook.data.DailyAppUsageEntity
import app.logibook.data.DailyTotalEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class PeriodAggregatorTest {

    private val today = LocalDate.of(2026, 12, 6)
    private fun app(day: String, pkg: String, min: Long) = DailyAppUsageEntity(day, pkg, min * 60_000, 3, 0, 0)
    private fun total(day: String, min: Long, unlocks: Int) = DailyTotalEntity(day, min * 60_000, 1, 3, false, 0, unlocks)

    private val apps = (1..5).flatMap { listOf(app("2026-12-0$it", "yt", 60), app("2026-12-0$it", "wa", 30)) }
    private val totals = (1..5).map { total("2026-12-0$it", 90, 50) }
    private val baseline = Baseline.from(apps, totals, today)!!

    @Test
    fun weekRangeStartsMonday() {
        assertEquals(LocalDate.of(2026, 11, 30) to LocalDate.of(2026, 12, 6), Period.WEEK.range(today))
    }

    @Test
    fun baselineAveragesRecordedDays() {
        assertEquals(60 * 60_000L, baseline.appMsPerDay["yt"])
        assertEquals(50.0, baseline.unlocksPerDay, 0.0)
    }

    @Test
    fun missingPastDaysAreSimulatedAndMarked() {
        val s = PeriodAggregator.summarize(Period.MONTH, LocalDate.of(2026, 11, 15), today, apps, totals, baseline, simulate = true)
        assertEquals(30, s.simulatedDays)
        assertEquals(0, s.realDays)
        assertTrue(s.apps.all { it.simulated })
        assertTrue(s.totalMs in (30 * 90 * 60_000L / 2)..(30 * 90 * 60_000L * 3 / 2))
    }

    @Test
    fun simulationIsDeterministicAndOptional() {
        val a = PeriodAggregator.summarize(Period.MONTH, LocalDate.of(2026, 11, 15), today, apps, totals, baseline, true)
        val b = PeriodAggregator.summarize(Period.MONTH, LocalDate.of(2026, 11, 15), today, apps, totals, baseline, true)
        assertEquals(a, b)
        val off = PeriodAggregator.summarize(Period.MONTH, LocalDate.of(2026, 11, 15), today, apps, totals, baseline, false)
        assertEquals(0L, off.totalMs)
        assertFalse(off.hasSimulated)
    }

    @Test
    fun futureAndTodayAreNeverSimulated() {
        val s = PeriodAggregator.summarize(Period.MONTH, today, today, apps, totals, baseline, true)
        assertEquals(6, s.realDays) // Dec 1-5 recorded + today
        assertEquals(0, s.simulatedDays)
        assertEquals(25, s.days.count { it.future })
    }
}
