package app.logibook.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        UsageSessionEntity::class,
        DailyAppUsageEntity::class,
        DailyTotalEntity::class,
        IngestStateEntity::class,
        UnlockEventEntity::class,
        DiaryEntryEntity::class,
        ReminderEntity::class,
    ],
    version = 5,
    exportSchema = false,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun usageDao(): UsageDao
    abstract fun diaryDao(): DiaryDao
    abstract fun reminderDao(): ReminderDao

    companion object {
        fun create(context: Context): AppDatabase =
            Room.databaseBuilder(context.applicationContext, AppDatabase::class.java, "logibook.db")
                .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5)
                .build()

        /** Diary notes remember when they were last backed up. */
        private val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE diary_entries ADD COLUMN synced_at INTEGER")
            }
        }

        /** Calendar reminders: repeats and wall-clock time. */
        private val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE reminders ADD COLUMN repeat TEXT NOT NULL DEFAULT 'NONE'")
                db.execSQL("ALTER TABLE reminders ADD COLUMN repeat_days INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE reminders ADD COLUMN local_time TEXT")
            }
        }

        /** Voice Diary backup ids, so restores don't duplicate notes. */
        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE diary_entries ADD COLUMN ext_id TEXT")
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_diary_entries_ext_id ON diary_entries (ext_id)")
            }
        }

        /** Adds unlock tracking, the diary and reminders. */
        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE daily_totals ADD COLUMN unlock_count INTEGER NOT NULL DEFAULT 0")
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS unlock_events " +
                        "(ts INTEGER NOT NULL, day TEXT NOT NULL, PRIMARY KEY(ts))"
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS index_unlock_events_day ON unlock_events (day)")
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS diary_entries (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "created_at INTEGER NOT NULL, updated_at INTEGER, title TEXT NOT NULL, text TEXT NOT NULL, " +
                        "user_labels TEXT NOT NULL, auto_labels TEXT NOT NULL)"
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS index_diary_entries_created_at ON diary_entries (created_at)")
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS reminders (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "text TEXT NOT NULL, kind TEXT NOT NULL, trigger_at INTEGER NOT NULL, " +
                        "created_at INTEGER NOT NULL, state TEXT NOT NULL)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS index_reminders_state_trigger_at ON reminders (state, trigger_at)"
                )
                // Re-read the ~7 days Android still holds so unlock counts get backfilled.
                db.execSQL("DELETE FROM ingest_state")
            }
        }
    }
}
