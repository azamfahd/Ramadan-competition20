package com.example.presentation.screens.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.domain.model.AppSettings
import com.example.domain.model.Day
import com.example.domain.model.DayStatus
import com.example.domain.model.Section
import com.example.domain.model.Team
import com.example.domain.repository.PlannerRepository
import com.example.domain.usecase.contestant.GetContestantsUseCase
import com.example.domain.usecase.question.GetQuestionsUseCase
import com.example.domain.usecase.session.GetDaysUseCase
import com.example.domain.usecase.session.GetSectionsUseCase
import com.example.domain.usecase.settings.GetSettingsUseCase
import com.example.domain.usecase.team.GetTeamsUseCase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn

data class HomeUiState(
    val teams: List<Team> = emptyList(),
    val sections: List<Section> = emptyList(),
    val days: List<Day> = emptyList(),
    val contestantCount: Int = 0,
    val questionCount: Int = 0,
    val completedDaysCount: Int = 0,
    val preparedDaysCount: Int = 0,
    val totalAssignedQuestions: Int = 0,
    val activeDayId: Int = 1,
    val settings: AppSettings = AppSettings(),
    val isLoading: Boolean = true
)

class HomeViewModel(
    getTeams: GetTeamsUseCase,
    getContestants: GetContestantsUseCase,
    getQuestions: GetQuestionsUseCase,
    getDays: GetDaysUseCase,
    getSections: GetSectionsUseCase,
    plannerRepository: PlannerRepository? = null,
    getSettings: GetSettingsUseCase? = null
) : ViewModel() {

    private data class CoreHomeSnapshot(
        val teams: List<Team>,
        val contestantCount: Int,
        val questionCount: Int,
        val days: List<Day>,
        val sections: List<Section>
    )

    private val coreFlow = combine(
        getTeams(),
        getContestants(),
        getQuestions(),
        getDays(),
        getSections()
    ) { teams, contestants, questions, days, sections ->
        CoreHomeSnapshot(
            teams = teams,
            contestantCount = contestants.size,
            questionCount = questions.size,
            days = days,
            sections = sections.sortedWith(compareBy<Section> { it.sortOrder }.thenBy { it.id })
        )
    }

    val uiState: StateFlow<HomeUiState> = combine(
        coreFlow,
        plannerRepository?.observeAllAssignments() ?: flowOf(emptyList()),
        getSettings?.invoke() ?: flowOf(AppSettings())
    ) { core, assignments, settings ->
        val completed = core.days.count { it.status == DayStatus.COMPLETED }
        val inProgress = core.days.firstOrNull { it.status == DayStatus.IN_PROGRESS }
        val nextPending = core.days.firstOrNull { it.status == DayStatus.PENDING }
        val activeDay = inProgress?.id ?: nextPending?.id ?: 1
        val preparedDays = assignments.map { it.dayId }.distinct().size.coerceIn(0, 30)

        HomeUiState(
            teams = core.teams,
            sections = core.sections,
            days = core.days,
            contestantCount = core.contestantCount,
            questionCount = core.questionCount,
            completedDaysCount = completed,
            preparedDaysCount = preparedDays,
            totalAssignedQuestions = assignments.size,
            activeDayId = activeDay,
            settings = settings,
            isLoading = false
        )
    }.flowOn(Dispatchers.Default).stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = HomeUiState()
    )
}
