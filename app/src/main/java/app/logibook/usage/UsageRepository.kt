package app.logibook.usage

import androidx.room.withTransaction
import app.logibook.data.AppDatabase
import app.logibook.data.IngestStateEntity
import app.logibook.data.UnlockEventEntity
import app.logibook.data.UsageSessionEntity
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/**
 * Reads usage events from the OS and maintains the local SQLite tables. Nothing here performs I/O
 * beyond UsageStatsManager and the app's own database.
 */
class UsageRepository(
    private val db: AppDatabase,
    private val reader: UsageEventReader,
) {
    private val dao = db.usageDao()
    private val mutex = Mutex()

    val hasUsageAccess: Boolean get() = reader.hasUsageAccess()

    fun observeAppUsageBetween(start: LocalDate, end: LocalDate) =
        dao.observeAppUsageBetween(start.toString(), end.toString())

    fun observeTotalsBetween(start: LocalDate, end: LocalDate) =
        dao.observeTotalsBetween(start.toString(), end.toString())

    /**
     * Pulls events since the stored cursor, upserts sessions and rebuilds aggregates for the days
     * that changed. The cursor parks at the start of any still-open session so the next run
     * re-reads it and extends the same row (sessions are keyed by package + start).
     */
    suspend fun ingest(now: Long = System.currentTimeMillis()): Int = mutex.withLock {
        if (!reader.hasUsageAccess()) return 0

        val zone = ZoneId.systemDefault()
        val cursor = dao.getState(KEY_CURSOR)?.toLongOrNull() ?: (now - INITIAL_BACKFILL_MS)
        val begin = maxOf(cursor - LOOKBACK_MS, now - MAX_EVENT_AGE_MS)

        val events = reader.readEvents(begin, now)
        val result = SessionBuilder.build(events, now)
        val excluded = reader.launcherPackages()

        val rows = (result.closed + listOfNotNull(result.open))
            .filter { it.packageName !in excluded }
            .flatMap { SessionBuilder.splitByDay(it, zone) }
            .map { (day, s) ->
                UsageSessionEntity(s.packageName, s.start, s.end, s.duration, day.toString())
            }
        val unlocks = events.filter { it.type == RawEvent.Type.UNLOCK }.map {
            UnlockEventEntity(it.timestamp, Instant.ofEpochMilli(it.timestamp).atZone(zone).toLocalDate().toString())
        }
        val affectedDays = rows.mapTo(sortedSetOf<String>()) { it.day }
        unlocks.mapTo(affectedDays) { it.day }
        // Keep today's totals row present even before any usage is recorded.
        affectedDays += LocalDate.now(zone).toString()

        db.withTransaction {
            if (rows.isNotEmpty()) dao.upsertSessions(rows)
            if (unlocks.isNotEmpty()) dao.insertUnlocks(unlocks)
            affectedDays.forEach { dao.recomputeDay(it, now) }
            dao.putState(IngestStateEntity(KEY_CURSOR, (result.open?.start ?: now).toString()))
        }
        rows.size
    }

    /** End-of-day maintenance: final ingest, freeze past days, prune raw sessions if a retention is set. */
    suspend fun rollup(now: Long = System.currentTimeMillis()) {
        ingest(now)
        val today = LocalDate.now(ZoneId.systemDefault())
        mutex.withLock {
            db.withTransaction {
                dao.finalizeDaysBefore(today.toString())
                RAW_RETENTION_DAYS?.let { dao.pruneSessionsBefore(today.minusDays(it).toString()) }
            }
        }
    }

    companion object {
        private const val KEY_CURSOR = "event_cursor_ms"
        private const val DAY_MS = 24L * 60 * 60 * 1000

        /** UsageEvents are typically retained by the OS for roughly a week. */
        private const val INITIAL_BACKFILL_MS = 7 * DAY_MS
        private const val MAX_EVENT_AGE_MS = 10 * DAY_MS
        private const val LOOKBACK_MS = 1_000L

        /**
         * Raw sessions older than this many days are deleted; null keeps them forever (~10 MB/year
         * at heavy use). Daily aggregates are always kept.
         */
        val RAW_RETENTION_DAYS: Long? = null
    }
}
