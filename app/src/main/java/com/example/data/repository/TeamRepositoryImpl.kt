package com.example.data.repository

import com.example.data.local.dao.TeamDao
import com.example.data.mapper.TeamMapper
import com.example.domain.model.Team
import com.example.domain.repository.TeamRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class TeamRepositoryImpl(
    private val dao: TeamDao,
    private val mapper: TeamMapper
) : TeamRepository {
    override fun observeTeams(): Flow<List<Team>> =
        dao.observeAll().map { list -> list.map(mapper::toDomain) }

    override fun observeTeam(id: Int): Flow<Team?> =
        dao.observeById(id).map { it?.let(mapper::toDomain) }

    override suspend fun getTeam(id: Int): Team? =
        dao.getById(id)?.let(mapper::toDomain)

    override suspend fun updateTeam(team: Team) =
        dao.update(mapper.toEntity(team))
}
