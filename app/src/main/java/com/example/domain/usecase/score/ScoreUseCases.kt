package com.example.domain.usecase.score

import com.example.domain.model.LeaderboardEntry
import com.example.domain.repository.ContestantRepository
import com.example.domain.repository.ScoreRepository
import com.example.domain.repository.TeamRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine

class GetTeamTotalUseCase(
    private val scoreRepository: ScoreRepository
) {
    operator fun invoke(teamId: Int): Flow<Int> = scoreRepository.observeTeamTotal(teamId)
}

class GetContestantTotalUseCase(
    private val scoreRepository: ScoreRepository
) {
    operator fun invoke(contestantId: Int): Flow<Int> = scoreRepository.observeContestantTotal(contestantId)
}

class GetLeaderboardUseCase(
    private val teamRepository: TeamRepository,
    private val contestantRepository: ContestantRepository
) {
    fun observeTeamLeaderboard(): Flow<List<LeaderboardEntry>> =
        teamRepository.observeTeams().let { flow ->
            combine(flow) { (teams) ->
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
        }

    fun observeContestantLeaderboard(): Flow<List<LeaderboardEntry>> =
        combine(
            contestantRepository.observeAll(),
            teamRepository.observeTeams()
        ) { contestants, teams ->
            val teamMap = teams.associateBy { it.id }
            contestants.sortedByDescending { it.totalPoints }
                .mapIndexed { index, contestant ->
                    val team = teamMap[contestant.teamId]
                    LeaderboardEntry(
                        rank = index + 1,
                        id = contestant.id,
                        name = contestant.name,
                        teamName = team?.name,
                        colorHex = team?.color,
                        totalPoints = contestant.totalPoints
                    )
                }
        }
}
