package com.example.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.example.data.local.entity.AxisEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface AxisDao {
    @Query("SELECT * FROM axes ORDER BY name ASC")
    fun observeAll(): Flow<List<AxisEntity>>

    @Query("SELECT * FROM axes WHERE section_id = :sectionId ORDER BY id ASC")
    fun observeBySection(sectionId: Int): Flow<List<AxisEntity>>

    @Query("SELECT * FROM axes WHERE id = :id")
    suspend fun getById(id: Int): AxisEntity?

    @Query("SELECT * FROM axes WHERE LOWER(name) = LOWER(:name) LIMIT 1")
    suspend fun findByName(name: String): AxisEntity?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(entity: AxisEntity): Long

    @Update
    suspend fun update(entity: AxisEntity)

    @Query("DELETE FROM axes WHERE id = :id")
    suspend fun deleteById(id: Int)
}
