package app.logibook.data

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * One continuous foreground interval of an app, clipped to a single local day.
 * Keyed by (package, start) so re-ingesting overlapping event windows upserts instead of duplicating.
 */
@Entity(
    tableName = "usage_sessions",
    primaryKeys = ["package_name", "start_ts"],
    indices = [Index("day")],
)
data class UsageSessionEntity(
    @ColumnInfo(name = "package_name") val packageName: String,
    @ColumnInfo(name = "start_ts") val startTs: Long,
    @ColumnInfo(name = "end_ts") val endTs: Long,
    @ColumnInfo(name = "duration_ms") val durationMs: Long,
    /** Local date, ISO-8601 (yyyy-MM-dd). */
    @ColumnInfo(name = "day") val day: String,
)

/** Per-app daily aggregate. Kept indefinitely; raw sessions are pruned after a retention window. */
@Entity(tableName = "daily_app_usage", primaryKeys = ["day", "package_name"])
data class DailyAppUsageEntity(
    @ColumnInfo(name = "day") val day: String,
    @ColumnInfo(name = "package_name") val packageName: String,
    @ColumnInfo(name = "total_ms") val totalMs: Long,
    @ColumnInfo(name = "session_count") val sessionCount: Int,
    @ColumnInfo(name = "first_used_ts") val firstUsedTs: Long,
    @ColumnInfo(name = "last_used_ts") val lastUsedTs: Long,
)

/** Whole-device daily aggregate. `finalized` is set once the day has passed and the rollup ran. */
@Entity(tableName = "daily_totals", primaryKeys = ["day"])
data class DailyTotalEntity(
    @ColumnInfo(name = "day") val day: String,
    @ColumnInfo(name = "total_ms") val totalMs: Long,
    @ColumnInfo(name = "app_count") val appCount: Int,
    @ColumnInfo(name = "session_count") val sessionCount: Int,
    @ColumnInfo(name = "finalized") val finalized: Boolean,
    @ColumnInfo(name = "updated_at") val updatedAt: Long,
    @ColumnInfo(name = "unlock_count", defaultValue = "0") val unlockCount: Int = 0,
)

/** One device unlock (keyguard dismissed). Keyed by timestamp so re-ingesting is idempotent. */
@Entity(tableName = "unlock_events", primaryKeys = ["ts"], indices = [Index("day")])
data class UnlockEventEntity(
    @ColumnInfo(name = "ts") val ts: Long,
    @ColumnInfo(name = "day") val day: String,
)

/** A Voice Diary note. Labels are stored space-separated and already normalized. */
@Entity(tableName = "diary_entries", indices = [Index("created_at"), Index(value = ["ext_id"], unique = true)])
data class DiaryEntryEntity(
    @PrimaryKey(autoGenerate = true) @ColumnInfo(name = "id") val id: Long = 0,
    @ColumnInfo(name = "created_at") val createdAt: Long,
    @ColumnInfo(name = "updated_at") val updatedAt: Long?,
    @ColumnInfo(name = "title") val title: String,
    @ColumnInfo(name = "text") val text: String,
    @ColumnInfo(name = "user_labels") val userLabels: String,
    @ColumnInfo(name = "auto_labels") val autoLabels: String,
    /** Id from a Voice Diary backup, kept so restoring the same backup twice doesn't duplicate notes. */
    @ColumnInfo(name = "ext_id") val extId: String? = null,
    /** When the note was last included in a backup (exported or copied); null if never. */
    @ColumnInfo(name = "synced_at") val syncedAt: Long? = null,
)

@Entity(tableName = "reminders", indices = [Index(value = ["state", "trigger_at"])])
data class ReminderEntity(
    @PrimaryKey(autoGenerate = true) @ColumnInfo(name = "id") val id: Long = 0,
    @ColumnInfo(name = "text") val text: String,
    /** [ReminderKind] name. */
    @ColumnInfo(name = "kind") val kind: String,
    @ColumnInfo(name = "trigger_at") val triggerAt: Long,
    @ColumnInfo(name = "created_at") val createdAt: Long,
    /** [ReminderState] name. */
    @ColumnInfo(name = "state") val state: String,
    /** [RepeatKind] name. */
    @ColumnInfo(name = "repeat", defaultValue = "NONE") val repeat: String = RepeatKind.NONE.name,
    /** Weekday bit mask for [RepeatKind.WEEKLY]: bit 0 = Monday … bit 6 = Sunday. */
    @ColumnInfo(name = "repeat_days", defaultValue = "0") val repeatDays: Int = 0,
    /**
     * Wall-clock date and time (ISO local date-time) for calendar reminders, so they still ring at
     * "6:30 AM" after a time-zone change. Null for countdown timers, which are absolute.
     */
    @ColumnInfo(name = "local_time") val localTime: String? = null,
)

enum class ReminderKind { TIMER, REMINDER, POMODORO }

enum class ReminderState { PENDING, RINGING, DONE }

enum class RepeatKind { NONE, DAILY, WEEKDAYS, WEEKLY, YEARLY }

/** Small key/value table for ingestion bookkeeping (e.g. the event cursor). */
@Entity(tableName = "ingest_state", primaryKeys = ["key"])
data class IngestStateEntity(
    @ColumnInfo(name = "key") val key: String,
    @ColumnInfo(name = "value") val value: String,
)
