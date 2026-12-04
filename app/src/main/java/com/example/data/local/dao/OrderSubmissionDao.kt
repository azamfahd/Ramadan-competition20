package com.example.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.example.data.local.entity.OrderSubmissionEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface OrderSubmissionDao {
    @Query("SELECT * FROM order_submissions WHERE day_id = :dayId AND section_id = :sectionId ORDER BY rank ASC")
    fun observeByDayAndSection(dayId: Int, sectionId: Int): Flow<List<OrderSubmissionEntity>>

    @Query("SELECT * FROM order_submissions WHERE day_id = :dayId AND section_id = :sectionId ORDER BY rank ASC")
    suspend fun getByDayAndSection(dayId: Int, sectionId: Int): List<OrderSubmissionEntity>

    @Query("SELECT COUNT(*) FROM order_submissions WHERE day_id = :dayId AND section_id = :sectionId")
    suspend fun countByDayAndSection(dayId: Int, sectionId: Int): Int

    @Query("DELETE FROM order_submissions WHERE day_id = :dayId AND section_id = :sectionId AND team_id = :teamId")
    suspend fun deleteByDaySectionAndTeam(dayId: Int, sectionId: Int, teamId: Int)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(submission: OrderSubmissionEntity): Long
}
