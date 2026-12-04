package com.example.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.example.data.local.entity.ContestantEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface ContestantDao {
    @Query("SELECT * FROM contestants ORDER BY total_points DESC, display_number ASC, id ASC")
    fun observeAll(): Flow<List<ContestantEntity>>

    @Query(
        """
        SELECT * FROM contestants
        WHERE total_points != 0 OR id IN (
            SELECT DISTINCT contestant_id FROM score_transactions WHERE contestant_id IS NOT NULL
        )
        ORDER BY total_points DESC, display_number ASC, id ASC
        """
    )
    fun observeAllOrderedByPoints(): Flow<List<ContestantEntity>>

    @Query("SELECT * FROM contestants WHERE team_id = :teamId ORDER BY display_number ASC, id ASC")
    fun observeByTeam(teamId: Int): Flow<List<ContestantEntity>>

    @Query("SELECT * FROM contestants WHERE id = :id")
    fun observeById(id: Int): Flow<ContestantEntity?>

    @Query("SELECT * FROM contestants WHERE id = :id")
    suspend fun getById(id: Int): ContestantEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(contestant: ContestantEntity): Long

    @Update
    suspend fun update(contestant: ContestantEntity)

    @Query("DELETE FROM contestants WHERE id = :id")
    suspend fun delete(id: Int)

    @Query("UPDATE contestants SET is_leader = 0 WHERE team_id = :teamId")
    suspend fun clearLeaders(teamId: Int)

    @Query("UPDATE contestants SET is_leader = 1 WHERE id = :id")
    suspend fun setLeader(id: Int)

    @Query(
        """
        UPDATE contestants
        SET total_points = COALESCE(
            (SELECT SUM(delta) FROM score_transactions
             WHERE contestant_id = :contestantId), 0
        )
        WHERE id = :contestantId
        """
    )
    suspend fun recalculateTotal(contestantId: Int)
}
