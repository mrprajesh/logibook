package app.logibook.usage

import app.logibook.data.DailyAppUsageEntity
import app.logibook.data.DailyTotalEntity
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlin.math.roundToInt
import kotlin.random.Random

enum class Period(val label: String) {
    DAY("Day"), WEEK("Week"), MONTH("Month");

    /** Inclusive date range of the period containing [anchor]. Weeks start on Monday. */
    fun range(anchor: LocalDate): Pair<LocalDate, LocalDate> = when (this) {
        DAY -> anchor to anchor
        WEEK -> anchor.with(DayOfWeek.MONDAY).let { it to it.plusDays(6) }
        MONTH -> anchor.withDayOfMonth(1).let { it to it.withDayOfMonth(it.lengthOfMonth()) }
    }

    fun shift(anchor: LocalDate, steps: Long): LocalDate = when (this) {
        DAY -> anchor.plusDays(steps)
        WEEK -> anchor.plusWeeks(steps)
        MONTH -> anchor.plusMonths(steps)
    }
}

data class AppTotal(
    val packageName: String,
    val totalMs: Long,
    val opens: Int,
    /** True when part of [totalMs] comes from simulated days. */
    val simulated: Boolean,
)

data class DayPoint(val day: LocalDate, val totalMs: Long, val simulated: Boolean, val future: Boolean)

data class PeriodSummary(
    val period: Period,
    val start: LocalDate,
    val end: LocalDate,
    val totalMs: Long,
    val unlocks: Int,
    val opens: Int,
    val apps: List<AppTotal>,
    val days: List<DayPoint>,
    val realDays: Int,
    val simulatedDays: Int,
) {
    val hasSimulated: Boolean get() = simulatedDays > 0
}

/**
 * Typical day built from recorded data; used to fill days that have no recordings.
 * Simulated values are computed on the fly for display and never written to the database.
 */
data class Baseline(
    val appMsPerDay: Map<String, Long>,
    val appOpensPerDay: Map<String, Double>,
    val unlocksPerDay: Double,
) {
    companion object {
        /** Averages over recorded days before [today] (today is still partial). */
        fun from(
            apps: List<DailyAppUsageEntity>,
            totals: List<DailyTotalEntity>,
            today: LocalDate,
            topApps: Int = 15,
        ): Baseline? {
            val todayKey = today.toString()
            val realDays = totals.filter { it.totalMs > 0 && it.day < todayKey }
            if (realDays.isEmpty()) return null
            val dayKeys = realDays.mapTo(HashSet()) { it.day }
            val n = realDays.size.toDouble()
            val byApp = apps.filter { it.day in dayKeys }.groupBy { it.packageName }
            val top = byApp.entries.sortedByDescending { e -> e.value.sumOf { it.totalMs } }.take(topApps)
            return Baseline(
                appMsPerDay = top.associate { (pkg, rows) -> pkg to (rows.sumOf { it.totalMs } / n).toLong() },
                appOpensPerDay = top.associate { (pkg, rows) -> pkg to rows.sumOf { it.sessionCount } / n },
                unlocksPerDay = realDays.sumOf { it.unlockCount } / n,
            )
        }
    }
}

object PeriodAggregator {

    fun summarize(
        period: Period,
        anchor: LocalDate,
        today: LocalDate,
        apps: List<DailyAppUsageEntity>,
        totals: List<DailyTotalEntity>,
        baseline: Baseline?,
        simulate: Boolean,
    ): PeriodSummary {
        val (start, end) = period.range(anchor)
        val appsByDay = apps.groupBy { it.day }
        val totalsByDay = totals.associateBy { it.day }

        val realMs = HashMap<String, Long>()
        val simMs = HashMap<String, Long>()
        val opens = HashMap<String, Int>()
        val days = ArrayList<DayPoint>()
        var unlocks = 0
        var realDays = 0
        var simulatedDays = 0

        var day = start
        while (!day.isAfter(end)) {
            val key = day.toString()
            val total = totalsByDay[key]
            val recorded = appsByDay[key].orEmpty()
            when {
                day.isAfter(today) -> days += DayPoint(day, 0, simulated = false, future = true)

                recorded.isNotEmpty() || (total?.totalMs ?: 0) > 0 || day == today -> {
                    realDays++
                    recorded.forEach {
                        realMs.merge(it.packageName, it.totalMs, Long::plus)
                        opens.merge(it.packageName, it.sessionCount, Int::plus)
                    }
                    unlocks += total?.unlockCount ?: 0
                    days += DayPoint(day, recorded.sumOf { it.totalMs }, simulated = false, future = false)
                }

                simulate && baseline != null -> {
                    simulatedDays++
                    var dayMs = 0L
                    baseline.appMsPerDay.forEach { (pkg, ms) ->
                        val f = jitter(day, pkg)
                        val v = (ms * f).toLong()
                        simMs.merge(pkg, v, Long::plus)
                        opens.merge(pkg, ((baseline.appOpensPerDay[pkg] ?: 0.0) * f).roundToInt(), Int::plus)
                        dayMs += v
                    }
                    unlocks += (baseline.unlocksPerDay * jitter(day, "unlocks")).roundToInt()
                    days += DayPoint(day, dayMs, simulated = true, future = false)
                }

                else -> days += DayPoint(day, 0, simulated = false, future = false)
            }
            day = day.plusDays(1)
        }

        val appTotals = (realMs.keys + simMs.keys).map { pkg ->
            val sim = simMs[pkg] ?: 0L
            AppTotal(pkg, (realMs[pkg] ?: 0L) + sim, opens[pkg] ?: 0, simulated = sim > 0)
        }.sortedByDescending { it.totalMs }

        return PeriodSummary(
            period = period,
            start = start,
            end = end,
            totalMs = appTotals.sumOf { it.totalMs },
            unlocks = unlocks,
            opens = appTotals.sumOf { it.opens },
            apps = appTotals,
            days = days,
            realDays = realDays,
            simulatedDays = simulatedDays,
        )
    }

    /** Deterministic 0.5–1.5 multiplier so a simulated day looks the same every time it is shown. */
    private fun jitter(day: LocalDate, salt: String): Double =
        0.5 + Random(day.toEpochDay() * 1_000_003 + salt.hashCode()).nextDouble()

    /** Days between two dates inclusive; handy for UI captions. */
    fun dayCount(start: LocalDate, end: LocalDate): Long = ChronoUnit.DAYS.between(start, end) + 1
}
