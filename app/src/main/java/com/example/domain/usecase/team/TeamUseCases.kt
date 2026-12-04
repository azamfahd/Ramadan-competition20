package com.example.domain.usecase.team

import com.example.domain.model.Team
import com.example.domain.repository.TeamRepository
import kotlinx.coroutines.flow.Flow

class GetTeamsUseCase(
    private val repository: TeamRepository
) {
    operator fun invoke(): Flow<List<Team>> = repository.observeTeams()
}

class GetTeamUseCase(
    private val repository: TeamRepository
) {
    operator fun invoke(teamId: Int): Flow<Team?> = repository.observeTeam(teamId)
}

class UpdateTeamUseCase(
    private val repository: TeamRepository
) {
    suspend operator fun invoke(team: Team): Result<Unit> = runCatching {
        require(team.name.isNotBlank()) { "اسم الفريق لا يمكن أن يكون فارغاً" }
        repository.updateTeam(team)
    }
}
