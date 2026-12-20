package com.example.domain.usecase.leaderboard

import com.example.domain.model.DayReport
import com.example.domain.repository.LeaderboardRepository
import kotlinx.coroutines.flow.Flow

class GetDayReportUseCase(
    private val repo: LeaderboardRepository
) {
    operator fun invoke(dayId: Int): Flow<DayReport> = repo.observeDayReport(dayId)
}
