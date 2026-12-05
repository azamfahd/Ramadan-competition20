package com.example.presentation.screens.results

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.domain.model.LeaderboardEntry
import com.example.domain.usecase.score.GetLeaderboardUseCase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn

data class LeaderboardUiState(
    val teamEntries: List<LeaderboardEntry> = emptyList(),
    val contestantEntries: List<LeaderboardEntry> = emptyList(),
    val isLoading: Boolean = true
)

class LeaderboardViewModel(
    getLeaderboard: GetLeaderboardUseCase
) : ViewModel() {

    val uiState: StateFlow<LeaderboardUiState> = combine(
        getLeaderboard.observeTeamLeaderboard(),
        getLeaderboard.observeContestantLeaderboard()
    ) { teams, contestants ->
        LeaderboardUiState(
            teamEntries = teams,
            contestantEntries = contestants,
            isLoading = false
        )
    }.flowOn(Dispatchers.Default).stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = LeaderboardUiState()
    )
}
