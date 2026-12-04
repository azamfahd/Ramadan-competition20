package com.example.data.repository

import com.example.data.local.dao.ScoreTransactionDao
import com.example.data.local.dao.TeamDao
import com.example.data.mapper.ScoreTransactionMapper
import com.example.domain.model.LeaderboardEntry
import com.example.domain.model.ScoreTransaction
import com.example.domain.repository.ScoreRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class ScoreRepositoryImpl(
    private val transactionDao: ScoreTransactionDao,
    private val teamDao: TeamDao,
    private val mapper: ScoreTransactionMapper
) : ScoreRepository {

    override fun observeTeamTotal(teamId: Int): Flow<Int> =
        transactionDao.observeTeamTotal(teamId)

    override fun observeContestantTotal(contestantId: Int): Flow<Int> =
        transactionDao.observeContestantTotal(contestantId)

    override fun observeLeaderboard(): Flow<List<LeaderboardEntry>> =
        teamDao.observeAll().map { teams ->
            teams.sortedByDescending { it.totalPoints }
                .mapIndexed { index, team ->
                    LeaderboardEntry(
                        rank = index + 1,
                        id = team.id,
                        name = team.name,
                        colorHex = team.color,
                        totalPoints = team.totalPoints
                    )
                }
        }

    override fun observeDayTransactions(dayId: Int): Flow<List<ScoreTransaction>> =
        transactionDao.observeDayTransactions(dayId).map { list ->
            list.map { mapper.toDomain(it) }
        }

    override suspend fun getLastTransaction(): ScoreTransaction? =
        transactionDao.getLastTransaction()?.let { mapper.toDomain(it) }

    override suspend fun getLatestActiveTransaction(dayId: Int): ScoreTransaction? =
        transactionDao.getLatestActive(dayId)?.let { mapper.toDomain(it) }
}
