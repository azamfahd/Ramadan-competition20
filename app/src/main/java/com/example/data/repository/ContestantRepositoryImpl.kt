package com.example.data.repository

import androidx.room.withTransaction
import com.example.data.local.dao.ContestantDao
import com.example.data.local.dao.ScoreTransactionDao
import com.example.data.local.db.AppDatabase
import com.example.data.mapper.ContestantMapper
import com.example.domain.model.Contestant
import com.example.domain.repository.ContestantRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

class ContestantRepositoryImpl(
    private val db: AppDatabase,
    private val contestantDao: ContestantDao,
    private val scoreDao: ScoreTransactionDao,
    private val mapper: ContestantMapper
) : ContestantRepository {

    override fun observeAll(): Flow<List<Contestant>> =
        contestantDao.observeAll().map { list -> list.map(mapper::toDomain) }

    override fun observeContestantsByTeam(teamId: Int): Flow<List<Contestant>> =
        contestantDao.observeByTeam(teamId).map { list ->
            list.map(mapper::toDomain).sortedBy { it.displayNumber }
        }

    override fun observeContestant(id: Int): Flow<Contestant?> =
        contestantDao.observeById(id).map { it?.let(mapper::toDomain) }

    override suspend fun getContestant(id: Int): Contestant? =
        contestantDao.getById(id)?.let(mapper::toDomain)

    override suspend fun addContestant(contestant: Contestant): Long =
        contestantDao.insert(mapper.toEntity(contestant))

    override suspend fun updateContestant(contestant: Contestant) =
        contestantDao.update(mapper.toEntity(contestant))

    override suspend fun deleteContestant(id: Int) {
        if (scoreDao.hasTransactionsForContestant(id)) {
            throw IllegalStateException(
                "لا يمكن حذف متسابق لديه سجل نقاط. يرجى التراجع عن حركاته أولاً."
            )
        }
        contestantDao.delete(id)
    }

    override suspend fun setLeader(teamId: Int, contestantId: Int) {
        db.withTransaction {
            contestantDao.clearLeaders(teamId)
            contestantDao.setLeader(contestantId)
        }
    }

    override suspend fun nextDisplayNumber(teamId: Int): Int {
        val current = contestantDao.observeByTeam(teamId).first()
        val used = current.map { it.displayNumber }.toSet()
        var n = 1
        while (n in used) n++
        return n
    }
}
