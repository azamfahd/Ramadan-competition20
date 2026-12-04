package com.example.domain.repository

import com.example.domain.model.LeaderboardEntry
import com.example.domain.model.ScoreTransaction
import kotlinx.coroutines.flow.Flow

/**
 * واجهة القراءة من محرك النقاط (CQRS Read Side).
 */
interface ScoreRepository {
    fun observeTeamTotal(teamId: Int): Flow<Int>
    fun observeContestantTotal(contestantId: Int): Flow<Int>
    fun observeLeaderboard(): Flow<List<LeaderboardEntry>>
    fun observeDayTransactions(dayId: Int): Flow<List<ScoreTransaction>>
    suspend fun getLastTransaction(): ScoreTransaction?
    suspend fun getLatestActiveTransaction(dayId: Int): ScoreTransaction?
}
