package com.example.presentation.screens.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.domain.model.Day
import com.example.domain.model.DayStatus
import com.example.domain.model.Section
import com.example.domain.model.Team
import com.example.domain.usecase.contestant.GetContestantsUseCase
import com.example.domain.usecase.question.GetQuestionsUseCase
import com.example.domain.usecase.session.GetDaysUseCase
import com.example.domain.usecase.session.GetSectionsUseCase
import com.example.domain.usecase.team.GetTeamsUseCase
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

data class HomeUiState(
    val teams: List<Team> = emptyList(),
    val sections: List<Section> = emptyList(),
    val days: List<Day> = emptyList(),
    val contestantCount: Int = 0,
    val questionCount: Int = 0,
    val completedDaysCount: Int = 0,
    val activeDayId: Int = 1,
    val isLoading: Boolean = true
)

class HomeViewModel(
    getTeams: GetTeamsUseCase,
    getContestants: GetContestantsUseCase,
    getQuestions: GetQuestionsUseCase,
    getDays: GetDaysUseCase,
    getSections: GetSectionsUseCase
) : ViewModel() {

    val uiState: StateFlow<HomeUiState> = combine(
        getTeams(),
        getContestants(),
        getQuestions(),
        getDays(),
        getSections()
    ) { teams, contestants, questions, days, sections ->
        val completed = days.count { it.status == DayStatus.COMPLETED }
        val inProgress = days.firstOrNull { it.status == DayStatus.IN_PROGRESS }
        val nextPending = days.firstOrNull { it.status == DayStatus.PENDING }
        val activeDay = inProgress?.id ?: nextPending?.id ?: 1

        HomeUiState(
            teams = teams,
            sections = sections,
            days = days,
            contestantCount = contestants.size,
            questionCount = questions.size,
            completedDaysCount = completed,
            activeDayId = activeDay,
            isLoading = false
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = HomeUiState()
    )
}
