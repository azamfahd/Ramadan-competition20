package com.example.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.example.data.local.entity.TransferEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface TransferDao {
    @Query("SELECT * FROM transfers WHERE day_id = :dayId ORDER BY created_at DESC, id DESC")
    fun observeByDay(dayId: Int): Flow<List<TransferEntity>>

    @Query("SELECT * FROM transfers WHERE day_id = :dayId ORDER BY created_at DESC, id DESC")
    suspend fun getByDay(dayId: Int): List<TransferEntity>

    @Query("SELECT * FROM transfers WHERE related_answer_id = :answerId")
    suspend fun getByRelatedAnswerId(answerId: Long): List<TransferEntity>

    @Query("DELETE FROM transfers WHERE related_answer_id = :answerId")
    suspend fun deleteByRelatedAnswerId(answerId: Long)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(transfer: TransferEntity): Long
}
