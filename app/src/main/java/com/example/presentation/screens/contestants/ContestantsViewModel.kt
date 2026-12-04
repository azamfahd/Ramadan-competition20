package com.example.presentation.screens.contestants

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.domain.model.Contestant
import com.example.domain.model.Team
import com.example.domain.usecase.contestant.DeleteContestantUseCase
import com.example.domain.usecase.contestant.GetContestantsUseCase
import com.example.domain.usecase.contestant.SetLeaderUseCase
import com.example.domain.usecase.team.GetTeamUseCase
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class ContestantsUiState(
    val team: Team? = null,
    val contestants: List<Contestant> = emptyList(),
    val isLoading: Boolean = true
)

sealed interface ContestantsEvent {
    data class Error(val message: String) : ContestantsEvent
    data class Info(val message: String) : ContestantsEvent
}

class ContestantsViewModel(
    private val teamId: Int,
    getTeam: GetTeamUseCase,
    getContestants: GetContestantsUseCase,
    private val deleteContestant: DeleteContestantUseCase,
    private val setLeader: SetLeaderUseCase
) : ViewModel() {

    val uiState: StateFlow<ContestantsUiState> = combine(
        getTeam(teamId),
        getContestants(teamId)
    ) { team, list ->
        ContestantsUiState(
            team = team,
            contestants = list,
            isLoading = false
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = ContestantsUiState()
    )

    private val _events = Channel<ContestantsEvent>(Channel.BUFFERED)
    val events = _events.receiveAsFlow()

    fun makeLeader(contestantId: Int) {
        viewModelScope.launch {
            setLeader(teamId, contestantId)
                .onSuccess {
                    _events.send(ContestantsEvent.Info("تم تعيين قائد الفريق"))
                }
                .onFailure { err ->
                    _events.send(ContestantsEvent.Error(err.message ?: "تعذر تعيين القائد"))
                }
        }
    }

    fun delete(contestantId: Int) {
        viewModelScope.launch {
            deleteContestant(contestantId)
                .onSuccess {
                    _events.send(ContestantsEvent.Info("تم حذف المتسابق"))
                }
                .onFailure { err ->
                    _events.send(ContestantsEvent.Error(err.message ?: "تعذر حذف المتسابق"))
                }
        }
    }
}
