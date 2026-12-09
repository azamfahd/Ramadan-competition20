package com.example.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.example.data.local.entity.SectionEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface SectionDao {
    @Query("SELECT * FROM sections ORDER BY sort_order ASC, id ASC")
    fun observeAll(): Flow<List<SectionEntity>>

    @Query("SELECT * FROM sections ORDER BY sort_order ASC, id ASC")
    suspend fun getAll(): List<SectionEntity>

    @Query("SELECT * FROM sections WHERE id = :id")
    suspend fun getById(id: Int): SectionEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(sections: List<SectionEntity>)

    @Update
    suspend fun update(section: SectionEntity)

    @Update
    suspend fun updateAll(sections: List<SectionEntity>)
}
