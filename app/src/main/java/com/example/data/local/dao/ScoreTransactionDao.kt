package com.example.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.example.data.local.entity.ScoreTransactionEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface ScoreTransactionDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: ScoreTransactionEntity): Long

    @Query("SELECT * FROM score_transactions WHERE id = :id")
    suspend fun getById(id: Long): ScoreTransactionEntity?

    @Query("UPDATE score_transactions SET is_reversed = 1 WHERE id = :id")
    suspend fun markReversed(id: Long)

    @Query(
        """
        SELECT COALESCE(SUM(delta), 0)
        FROM score_transactions
        WHERE team_id = :teamId AND contestant_id IS NULL
        """
    )
    fun observeTeamTotal(teamId: Int): Flow<Int>

    @Query(
        """
        SELECT COALESCE(SUM(delta), 0)
        FROM score_transactions
        WHERE contestant_id = :contestantId
        """
    )
    fun observeContestantTotal(contestantId: Int): Flow<Int>

    @Query(
        """
        SELECT * FROM score_transactions
        WHERE day_id = :dayId
        ORDER BY created_at DESC, id DESC
        """
    )
    fun observeDayTransactions(dayId: Int): Flow<List<ScoreTransactionEntity>>

    @Query(
        """
        SELECT * FROM score_transactions
        ORDER BY created_at DESC, id DESC
        LIMIT 1
        """
    )
    suspend fun getLastTransaction(): ScoreTransactionEntity?

    @Query(
        """
        SELECT * FROM score_transactions
        WHERE day_id = :dayId
          AND is_reversed = 0
          AND reason NOT LIKE 'تراجع:%'
        ORDER BY created_at DESC, id DESC
        LIMIT 1
        """
    )
    suspend fun getLatestActive(dayId: Int): ScoreTransactionEntity?

    @Query("SELECT COUNT(*) > 0 FROM score_transactions WHERE contestant_id = :contestantId")
    suspend fun hasTransactionsForContestant(contestantId: Int): Boolean

    @Query(
        """
        SELECT * FROM score_transactions
        WHERE related_answer_id = :answerId
          AND is_reversed = 0
          AND reason NOT LIKE 'تراجع:%'
        """
    )
    suspend fun getByRelatedAnswerId(answerId: Long): List<ScoreTransactionEntity>

    @Query(
        """
        SELECT team_id, COALESCE(SUM(delta), 0) AS dayPoints
        FROM score_transactions
        WHERE day_id = :dayId AND team_id IS NOT NULL AND contestant_id IS NULL
        GROUP BY team_id
        """
    )
    fun observeTeamDayTotals(dayId: Int): Flow<List<TeamDayTotalRow>>

    @Query("SELECT * FROM score_transactions ORDER BY day_id ASC, section_id ASC, id ASC")
    suspend fun getAllOrdered(): List<ScoreTransactionEntity>
}

data class TeamDayTotalRow(
    val team_id: Int,
    val dayPoints: Int
)
