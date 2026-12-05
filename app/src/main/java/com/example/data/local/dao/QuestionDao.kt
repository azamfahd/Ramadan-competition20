package com.example.data.local.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.example.data.local.entity.QuestionEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface QuestionDao {
    @Query("SELECT * FROM questions WHERE is_archived = 0 ORDER BY section_id ASC, id DESC")
    fun observeAll(): Flow<List<QuestionEntity>>

    @Query("SELECT * FROM questions ORDER BY section_id ASC, id DESC")
    fun observeAllIncludingArchived(): Flow<List<QuestionEntity>>

    @Query("SELECT * FROM questions WHERE section_id = :sectionId AND is_archived = 0 ORDER BY id DESC")
    fun observeBySection(sectionId: Int): Flow<List<QuestionEntity>>

    @Query("SELECT * FROM questions WHERE id = :id")
    fun observeById(id: Int): Flow<QuestionEntity?>

    @Query("SELECT * FROM questions WHERE id = :id")
    suspend fun getById(id: Int): QuestionEntity?

    @Query("SELECT text FROM questions")
    suspend fun getAllTexts(): List<String>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: QuestionEntity): Long

    @Insert
    suspend fun insertAll(entities: List<QuestionEntity>): List<Long>

    @Update
    suspend fun update(entity: QuestionEntity)

    @Delete
    suspend fun delete(entity: QuestionEntity)

    @Query("DELETE FROM questions WHERE id = :id")
    suspend fun deleteById(id: Int)

    @Query("UPDATE questions SET is_archived = :archived WHERE id = :id")
    suspend fun setArchived(id: Int, archived: Boolean)

    @Query("SELECT COUNT(*) FROM questions WHERE section_id = :sectionId AND is_archived = 0")
    suspend fun countBySection(sectionId: Int): Int

    @Query("SELECT COUNT(*) FROM questions WHERE is_archived = 0")
    suspend fun countAll(): Int

    @Query("UPDATE questions SET is_used = :used WHERE id = :id")
    suspend fun markUsed(id: Int, used: Boolean)
}
