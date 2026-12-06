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

    @Insert
    abstract suspend fun insert(entry: DiaryEntryEntity): Long

    @Update
    abstract suspend fun update(entry: DiaryEntryEntity)

    @Delete
    abstract suspend fun delete(entry: DiaryEntryEntity)
}
