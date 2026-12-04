package com.example.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.example.data.local.entity.DayEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface DayDao {
    @Query("SELECT * FROM days ORDER BY id ASC")
    fun observeAll(): Flow<List<DayEntity>>

    @Query("SELECT * FROM days WHERE id = :id")
    fun observeById(id: Int): Flow<DayEntity?>

    @Query("SELECT * FROM days WHERE id = :id")
    suspend fun getById(id: Int): DayEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(days: List<DayEntity>)

    @Query("UPDATE days SET status = :status, started_at = COALESCE(started_at, :timestamp) WHERE id = :dayId")
    suspend fun startDay(dayId: Int, status: String, timestamp: Long)

    @Query("UPDATE days SET status = :status, finished_at = :timestamp WHERE id = :dayId")
    suspend fun finishDay(dayId: Int, status: String, timestamp: Long)

    @Query("UPDATE days SET status = :status WHERE id = :dayId")
    suspend fun updateStatus(dayId: Int, status: String)

    @Query("UPDATE days SET current_section = :section WHERE id = :dayId")
    suspend fun updateCurrentSection(dayId: Int, section: Int)

    @Query("UPDATE days SET session_axis_id = :axisId WHERE id = :dayId")
    suspend fun updateSessionAxis(dayId: Int, axisId: Int?)
}
