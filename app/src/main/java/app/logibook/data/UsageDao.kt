package app.logibook.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
abstract class UsageDao {

    @Upsert
    abstract suspend fun upsertSessions(sessions: List<UsageSessionEntity>)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    abstract suspend fun insertUnlocks(unlocks: List<UnlockEventEntity>)

    @Query("DELETE FROM usage_sessions WHERE day < :beforeDay")
    abstract suspend fun pruneSessionsBefore(beforeDay: String): Int

    // --- Daily aggregates -------------------------------------------------------------------

    @Query("DELETE FROM daily_app_usage WHERE day = :day")
    abstract suspend fun clearDailyAppUsage(day: String)

    @Query(
        """
        INSERT INTO daily_app_usage (day, package_name, total_ms, session_count, first_used_ts, last_used_ts)
        SELECT day, package_name, SUM(duration_ms), COUNT(*), MIN(start_ts), MAX(end_ts)
        FROM usage_sessions
        WHERE day = :day
        GROUP BY package_name
        """
    )
    abstract suspend fun insertDailyAppUsageFromSessions(day: String)

    @Query(
        """
        INSERT OR REPLACE INTO daily_totals
            (day, total_ms, app_count, session_count, finalized, updated_at, unlock_count)
        SELECT :day,
               COALESCE(SUM(total_ms), 0),
               COUNT(*),
               COALESCE(SUM(session_count), 0),
               COALESCE((SELECT finalized FROM daily_totals WHERE day = :day), 0),
               :now,
               (SELECT COUNT(*) FROM unlock_events WHERE day = :day)
        FROM daily_app_usage
        WHERE day = :day
        """
    )
    abstract suspend fun upsertDailyTotalFromAppUsage(day: String, now: Long)

    /** Rebuild both aggregate tables for [day] from the raw sessions. */
    @Transaction
    open suspend fun recomputeDay(day: String, now: Long) {
        clearDailyAppUsage(day)
        insertDailyAppUsageFromSessions(day)
        upsertDailyTotalFromAppUsage(day, now)
    }

    @Query("UPDATE daily_totals SET finalized = 1 WHERE day < :today AND finalized = 0")
    abstract suspend fun finalizeDaysBefore(today: String): Int

    // --- Reads for UI ----------------------------------------------------------------------

    @Query("SELECT * FROM daily_app_usage WHERE day BETWEEN :start AND :end")
    abstract fun observeAppUsageBetween(start: String, end: String): Flow<List<DailyAppUsageEntity>>

    @Query("SELECT * FROM daily_totals WHERE day BETWEEN :start AND :end ORDER BY day")
    abstract fun observeTotalsBetween(start: String, end: String): Flow<List<DailyTotalEntity>>

    // --- Ingest state ----------------------------------------------------------------------

    @Query("SELECT value FROM ingest_state WHERE key = :key")
    abstract suspend fun getState(key: String): String?

    @Upsert
    abstract suspend fun putState(state: IngestStateEntity)
}
