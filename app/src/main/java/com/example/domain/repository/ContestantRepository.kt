package com.example.domain.repository

import com.example.domain.model.Contestant
import kotlinx.coroutines.flow.Flow

interface ContestantRepository {
    fun observeAll(): Flow<List<Contestant>>
    fun observeContestantsByTeam(teamId: Int): Flow<List<Contestant>>
    fun observeContestant(id: Int): Flow<Contestant?>
    suspend fun getContestant(id: Int): Contestant?
    suspend fun addContestant(contestant: Contestant): Long
    suspend fun updateContestant(contestant: Contestant)
    suspend fun deleteContestant(id: Int)
    suspend fun setLeader(teamId: Int, contestantId: Int)
    suspend fun nextDisplayNumber(teamId: Int): Int
}
