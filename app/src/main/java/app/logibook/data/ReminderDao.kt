package app.logibook.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
abstract class ReminderDao {

    @Query("SELECT * FROM reminders WHERE state IN ('PENDING', 'RINGING') ORDER BY trigger_at")
    abstract fun observeActive(): Flow<List<ReminderEntity>>

    @Query("SELECT * FROM reminders WHERE state = 'PENDING'")
    abstract suspend fun getPending(): List<ReminderEntity>

    @Query("SELECT * FROM reminders WHERE state = 'PENDING' AND local_time IS NOT NULL")
    abstract suspend fun getPendingCalendar(): List<ReminderEntity>

    @Query("SELECT * FROM reminders WHERE id = :id")
    abstract suspend fun get(id: Long): ReminderEntity?

    @Insert
    abstract suspend fun insert(reminder: ReminderEntity): Long

    @Update
    abstract suspend fun update(reminder: ReminderEntity)

    @Query("DELETE FROM reminders WHERE id = :id")
    abstract suspend fun delete(id: Long)
}
