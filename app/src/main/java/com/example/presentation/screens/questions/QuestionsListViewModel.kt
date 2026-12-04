package com.example.presentation.screens.questions

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.domain.model.Axis
import com.example.domain.model.Question
import com.example.domain.model.Section
import com.example.domain.usecase.axis.GetAxesUseCase
import com.example.domain.usecase.question.DeleteQuestionUseCase
import com.example.domain.usecase.question.GetQuestionsUseCase
import com.example.domain.usecase.session.GetSectionsUseCase
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class QuestionsListState(
    val questions: List<Question> = emptyList(),
    val sections: List<Section> = emptyList(),
    val axes: List<Axis> = emptyList(),
    val selectedSectionId: Int? = null,
    val selectedAxisId: Int? = null,
    val searchQuery: String = "",
    val isLoading: Boolean = true
) {
    val filteredQuestions: List<Question>
        get() = questions.filter { q ->
            (selectedSectionId == null || q.sectionId == selectedSectionId) &&
                (selectedAxisId == null || q.axisId == selectedAxisId) &&
                (searchQuery.isBlank() ||
                    q.text.contains(searchQuery, ignoreCase = true) ||
                    q.answer.contains(searchQuery, ignoreCase = true))
        }
}

sealed interface QuestionsListEvent {
    data class Error(val message: String) : QuestionsListEvent
    data object Deleted : QuestionsListEvent
}

class QuestionsListViewModel(
    getQuestions: GetQuestionsUseCase,
    getSections: GetSectionsUseCase,
    getAxes: GetAxesUseCase,
    private val deleteQuestion: DeleteQuestionUseCase
) : ViewModel() {

    private data class FilterState(
        val sectionId: Int? = null,
        val axisId: Int? = null,
        val query: String = ""
    )

    private val filterState = MutableStateFlow(FilterState())

    private val _events = Channel<QuestionsListEvent>(Channel.BUFFERED)
    val events = _events.receiveAsFlow()

    val uiState: StateFlow<QuestionsListState> = combine(
        getQuestions(),
        getSections(),
        getAxes(),
        filterState
    ) { questions, sections, axes, filter ->
        QuestionsListState(
            questions = questions,
            sections = sections,
            axes = axes,
            selectedSectionId = filter.sectionId,
            selectedAxisId = filter.axisId,
            searchQuery = filter.query,
            isLoading = false
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = QuestionsListState()
    )

    fun setSection(id: Int?) = filterState.update {
        it.copy(sectionId = id, axisId = null)
    }

    fun setAxis(id: Int?) = filterState.update {
        it.copy(axisId = id)
    }

    fun setQuery(query: String) = filterState.update {
        it.copy(query = query)
    }

    fun delete(id: Int) {
        viewModelScope.launch {
            deleteQuestion(id)
                .onSuccess { _events.send(QuestionsListEvent.Deleted) }
                .onFailure { err ->
                    _events.send(QuestionsListEvent.Error(err.message ?: "فشل حذف السؤال"))
                }
        }
    }
}
