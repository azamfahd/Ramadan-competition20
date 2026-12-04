package com.example.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.example.data.local.entity.TeamEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface TeamDao {
    @Query("SELECT * FROM teams ORDER BY id ASC")
    fun observeAll(): Flow<List<TeamEntity>>

    @Query("SELECT * FROM teams ORDER BY total_points DESC, id ASC")
    fun observeAllOrderedByPoints(): Flow<List<TeamEntity>>

    @Query("SELECT * FROM teams WHERE id = :id")
    fun observeById(id: Int): Flow<TeamEntity?>

    @Query("SELECT * FROM teams WHERE id = :id")
    suspend fun getById(id: Int): TeamEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(team: TeamEntity): Long

    @Update
    suspend fun update(team: TeamEntity)

    @Query("DELETE FROM teams WHERE id = :id")
    suspend fun delete(id: Int)

    @Query(
        """
        UPDATE teams
        SET total_points = COALESCE(
            (SELECT SUM(delta) FROM score_transactions
             WHERE team_id = :teamId AND contestant_id IS NULL), 0
        )
        WHERE id = :teamId
        """
    )
    suspend fun recalculateTotal(teamId: Int)
}
