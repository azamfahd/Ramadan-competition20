package com.example.domain.repository

import com.example.domain.model.Team
import kotlinx.coroutines.flow.Flow

interface TeamRepository {
    fun observeTeams(): Flow<List<Team>>
    fun observeTeam(id: Int): Flow<Team?>
    suspend fun getTeam(id: Int): Team?
    suspend fun updateTeam(team: Team)
}
