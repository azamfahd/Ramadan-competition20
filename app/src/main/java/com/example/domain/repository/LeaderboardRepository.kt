package com.example.domain.repository

import com.example.domain.model.Contestant
import com.example.domain.model.DayReport
import com.example.domain.model.Team
import kotlinx.coroutines.flow.Flow

interface LeaderboardRepository {
    fun observeTeamLeaderboard(): Flow<List<Team>>
    fun observeContestantLeaderboard(): Flow<List<Contestant>>
    fun observeDayReport(dayId: Int): Flow<DayReport>
}
