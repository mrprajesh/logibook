package app.logibook.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
abstract class DiaryDao {

    @Query("SELECT * FROM diary_entries ORDER BY created_at DESC")
    abstract fun observeAll(): Flow<List<DiaryEntryEntity>>

    @Query("SELECT * FROM diary_entries ORDER BY created_at DESC")
    abstract suspend fun getAll(): List<DiaryEntryEntity>

    @Insert
    abstract suspend fun insert(entry: DiaryEntryEntity): Long

    @Insert
    abstract suspend fun insertAll(entries: List<DiaryEntryEntity>)

    @Update
    abstract suspend fun updateAll(entries: List<DiaryEntryEntity>)

    @Update
    abstract suspend fun update(entry: DiaryEntryEntity)

    @Delete
    abstract suspend fun delete(entry: DiaryEntryEntity)
}
