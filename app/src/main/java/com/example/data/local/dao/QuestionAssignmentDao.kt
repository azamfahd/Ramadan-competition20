package com.example.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.example.data.local.entity.QuestionAssignmentEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface QuestionAssignmentDao {
    @Query("SELECT * FROM question_assignments ORDER BY day_id ASC, section_id ASC, sequence_order ASC")
    fun observeAll(): Flow<List<QuestionAssignmentEntity>>

    @Query("SELECT * FROM question_assignments WHERE day_id = :dayId ORDER BY section_id ASC, sequence_order ASC")
    fun observeByDay(dayId: Int): Flow<List<QuestionAssignmentEntity>>

    @Query("SELECT * FROM question_assignments WHERE day_id = :dayId AND section_id = :sectionId ORDER BY sequence_order ASC")
    suspend fun getByDayAndSection(dayId: Int, sectionId: Int): List<QuestionAssignmentEntity>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAll(entities: List<QuestionAssignmentEntity>): List<Long>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(entity: QuestionAssignmentEntity): Long

    @Query("DELETE FROM question_assignments WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM question_assignments WHERE day_id = :dayId AND section_id = :sectionId AND question_id = :questionId")
    suspend fun deleteByComposite(dayId: Int, sectionId: Int, questionId: Int)

    @Query("DELETE FROM question_assignments WHERE day_id = :dayId")
    suspend fun clearDay(dayId: Int)
}
