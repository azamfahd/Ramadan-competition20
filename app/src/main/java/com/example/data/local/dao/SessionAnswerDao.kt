package com.example.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.example.data.local.entity.SessionAnswerEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface SessionAnswerDao {
    @Query("SELECT * FROM session_answers ORDER BY created_at ASC, id ASC")
    fun observeAll(): Flow<List<SessionAnswerEntity>>

    @Query("SELECT * FROM session_answers WHERE day_id = :dayId ORDER BY created_at ASC, id ASC")
    fun observeByDay(dayId: Int): Flow<List<SessionAnswerEntity>>

    @Query("SELECT * FROM session_answers WHERE day_id = :dayId AND section_id = :sectionId ORDER BY created_at ASC, id ASC")
    fun observeByDayAndSection(dayId: Int, sectionId: Int): Flow<List<SessionAnswerEntity>>

    @Query("SELECT * FROM session_answers WHERE day_id = :dayId AND section_id = :sectionId ORDER BY created_at ASC, id ASC")
    suspend fun getByDayAndSection(dayId: Int, sectionId: Int): List<SessionAnswerEntity>

    @Query("SELECT * FROM session_answers WHERE day_id = :dayId ORDER BY created_at DESC, id DESC LIMIT 1")
    suspend fun getLastForDay(dayId: Int): SessionAnswerEntity?

    @Query("DELETE FROM session_answers WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("SELECT COUNT(*) FROM session_answers WHERE question_id = :questionId")
    suspend fun countByQuestionId(questionId: Int): Int

    @Query("SELECT DISTINCT contestant_id FROM session_answers WHERE day_id = :dayId AND section_id = 2 AND contestant_id IS NOT NULL")
    suspend fun getAnsweredContestantsInSection2(dayId: Int): List<Int>

    @Query(
        """
        SELECT section_id, team_id, COALESCE(SUM(points_awarded), 0) AS total
        FROM session_answers
        WHERE day_id = :dayId
        GROUP BY section_id, team_id
        """
    )
    fun observeDaySectionTotals(dayId: Int): Flow<List<DaySectionTotal>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(answer: SessionAnswerEntity): Long
}

data class DaySectionTotal(
    val section_id: Int,
    val team_id: Int?,
    val total: Int
)
