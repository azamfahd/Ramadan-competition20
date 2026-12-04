package com.example.domain.usecase.leaderboard

import com.example.domain.model.Contestant
import com.example.domain.model.DayReport
import com.example.domain.model.Team
import com.example.domain.repository.LeaderboardRepository
import kotlinx.coroutines.flow.Flow

class GetRankedLeaderboardUseCase(
    private val repo: LeaderboardRepository
) {
    fun teams(): Flow<List<Team>> = repo.observeTeamLeaderboard()
    fun contestants(): Flow<List<Contestant>> = repo.observeContestantLeaderboard()
}

class GetDayReportUseCase(
    private val repo: LeaderboardRepository
) {
    operator fun invoke(dayId: Int): Flow<DayReport> = repo.observeDayReport(dayId)
}
