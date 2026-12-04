package com.example.presentation.screens.teams

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.domain.model.Team
import com.example.domain.usecase.contestant.GetContestantsUseCase
import com.example.domain.usecase.team.GetTeamsUseCase
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

data class TeamsUiState(
    val teams: List<Team> = emptyList(),
    val contestantCounts: Map<Int, Int> = emptyMap(),
    val isLoading: Boolean = true
)

class TeamsViewModel(
    getTeams: GetTeamsUseCase,
    getContestants: GetContestantsUseCase
) : ViewModel() {

    val uiState: StateFlow<TeamsUiState> = combine(
        getTeams(),
        getContestants()
    ) { teams, contestants ->
        val counts = contestants.groupingBy { it.teamId }.eachCount()
        TeamsUiState(
            teams = teams,
            contestantCounts = counts,
            isLoading = false
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = TeamsUiState()
    )
}
