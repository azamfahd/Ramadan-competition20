package com.example.presentation.screens.days

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.domain.model.Day
import com.example.domain.model.Question
import com.example.domain.model.QuestionAssignment
import com.example.domain.model.Section
import com.example.domain.repository.AuditRepository
import com.example.domain.repository.PlannerRepository
import com.example.domain.usecase.question.GetQuestionsUseCase
import com.example.domain.usecase.session.GetDaysUseCase
import com.example.domain.usecase.session.GetSectionsUseCase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class DayPlannerState(
    val days: List<Day> = emptyList(),
    val sections: List<Section> = emptyList(),
    val questions: List<Question> = emptyList(),
    val assignments: List<QuestionAssignment> = emptyList(),
    val assignedDaysByQuestionId: Map<Int, List<Int>> = emptyMap(),
    val selectedDayId: Int? = null,
    val isLoading: Boolean = true,
    val isBusy: Boolean = false
) {
    fun assignmentsForDay(dayId: Int): List<QuestionAssignment> =
        assignments.filter { it.dayId == dayId }.sortedBy { it.sectionId }

    fun countForDay(dayId: Int): Int = assignments.count { it.dayId == dayId }
}

sealed interface DayPlannerEvent {
    data class Message(val text: String) : DayPlannerEvent
}

class DayPlannerViewModel(
    initialDayId: Int? = null,
    getDays: GetDaysUseCase,
    getSections: GetSectionsUseCase,
    getQuestions: GetQuestionsUseCase,
    private val plannerRepository: PlannerRepository,
    private val auditRepository: AuditRepository? = null
) : ViewModel() {

    private val _selectedDayId = MutableStateFlow(initialDayId?.takeIf { it in 1..30 })
    private val _isBusy = MutableStateFlow(false)
    private val _events = Channel<DayPlannerEvent>(Channel.BUFFERED)
    val events = _events.receiveAsFlow()

    val state: StateFlow<DayPlannerState> = combine(
        getDays(),
        getSections(),
        getQuestions(),
        plannerRepository.observeAllAssignments(),
        _selectedDayId
    ) { days, sections, questions, assignments, selectedDay ->
        val dayMap = assignments
            .groupBy({ it.questionId }, { it.dayId })
            .mapValues { (_, ids) -> ids.distinct().sorted() }
        DayPlannerState(
            days = days,
            sections = sections,
            questions = questions.filter { !it.isArchived },
            assignments = assignments,
            assignedDaysByQuestionId = dayMap,
            selectedDayId = selectedDay,
            isLoading = false,
            isBusy = _isBusy.value
        )
    }.flowOn(Dispatchers.Default).stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = DayPlannerState()
    )

    fun selectDay(dayId: Int?) {
        _selectedDayId.update { dayId?.takeIf { d -> d in 1..30 } }
    }

    fun assignQuestionToDay(dayId: Int, sectionId: Int, questionId: Int, isReserve: Boolean = false) {
        viewModelScope.launch {
            _isBusy.value = true
            runCatching { plannerRepository.assignQuestion(dayId, sectionId, questionId, isReserve) }
                .onSuccess {
                    auditRepository?.log(
                        "PLANNER_ASSIGN",
                        "day",
                        dayId.toString(),
                        "تخصيص السؤال #$questionId لليوم $dayId (الفقرة $sectionId)"
                    )
                    _events.send(DayPlannerEvent.Message("تم تخصيص السؤال لليوم $dayId"))
                }
                .onFailure { e -> _events.send(DayPlannerEvent.Message(e.message ?: "تعذر التخصيص")) }
            _isBusy.value = false
        }
    }

    fun removeAssignment(dayId: Int, sectionId: Int, questionId: Int) {
        viewModelScope.launch {
            _isBusy.value = true
            runCatching { plannerRepository.removeAssignment(dayId, sectionId, questionId) }
                .onSuccess { _events.send(DayPlannerEvent.Message("تمت إزالة السؤال من اليوم $dayId")) }
                .onFailure { e -> _events.send(DayPlannerEvent.Message(e.message ?: "تعذر الحذف")) }
            _isBusy.value = false
        }
    }

    fun clearDay(dayId: Int) {
        viewModelScope.launch {
            _isBusy.value = true
            runCatching { plannerRepository.clearDay(dayId) }
                .onSuccess {
                    auditRepository?.log("PLANNER_CLEAR_DAY", "day", dayId.toString(), "تفريغ أسئلة اليوم $dayId")
                    _events.send(DayPlannerEvent.Message("تم تفريغ خطة اليوم $dayId"))
                }
            _isBusy.value = false
        }
    }

    fun autoDistribute(targetDays: List<Int>, questionsPerDay: Int, fixedSectionId: Int?) {
        viewModelScope.launch {
            _isBusy.value = true
            runCatching {
                plannerRepository.autoDistributeQuestions(
                    targetDays = targetDays,
                    questionsPerDay = questionsPerDay,
                    fixedSectionId = fixedSectionId
                )
            }.onSuccess { count ->
                auditRepository?.log(
                    "PLANNER_AUTO_DISTRIBUTE",
                    "planner",
                    targetDays.size.toString(),
                    "توزيع تلقائي لعدد $count تخصيصاً بمعدل $questionsPerDay/يوم"
                )
                _events.send(DayPlannerEvent.Message("تم التوزيع الذكي ($count سؤال موزع)"))
            }.onFailure { e ->
                _events.send(DayPlannerEvent.Message(e.message ?: "تعذر التوزيع التلقائي"))
            }
            _isBusy.value = false
        }
    }
}
