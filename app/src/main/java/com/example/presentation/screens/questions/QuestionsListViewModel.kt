package com.example.presentation.screens.questions

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.domain.model.Axis
import com.example.domain.model.Question
import com.example.domain.model.QuestionType
import com.example.domain.model.Section
import com.example.domain.repository.AuditRepository
import com.example.domain.repository.QuestionRepository
import com.example.domain.usecase.axis.GetAxesUseCase
import com.example.domain.usecase.question.DeleteQuestionUseCase
import com.example.domain.usecase.question.GetQuestionsUseCase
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

data class QuestionsListState(
    val questions: List<Question> = emptyList(),
    val filteredQuestions: List<Question> = emptyList(),
    val sections: List<Section> = emptyList(),
    val axes: List<Axis> = emptyList(),
    val selectedSectionId: Int? = null,
    val selectedAxisId: Int? = null,
    val selectedType: QuestionType? = null,
    val showArchived: Boolean = false,
    val searchQuery: String = "",
    val isLoading: Boolean = true
)

sealed interface QuestionsListEvent {
    data class Error(val message: String) : QuestionsListEvent
    data object Deleted : QuestionsListEvent
    data class Info(val message: String) : QuestionsListEvent
}

class QuestionsListViewModel(
    getQuestions: GetQuestionsUseCase,
    getSections: GetSectionsUseCase,
    getAxes: GetAxesUseCase,
    private val deleteQuestion: DeleteQuestionUseCase,
    private val questionRepository: QuestionRepository? = null,
    private val auditRepository: AuditRepository? = null
) : ViewModel() {

    private data class FilterState(
        val sectionId: Int? = null,
        val axisId: Int? = null,
        val type: QuestionType? = null,
        val showArchived: Boolean = false,
        val query: String = ""
    )

    private val filterState = MutableStateFlow(FilterState())

    private val _events = Channel<QuestionsListEvent>(Channel.BUFFERED)
    val events = _events.receiveAsFlow()

    private val questionsFlow = questionRepository?.observeAllIncludingArchived() ?: getQuestions()

    val uiState: StateFlow<QuestionsListState> = combine(
        questionsFlow,
        getSections(),
        getAxes(),
        filterState
    ) { questions, sections, axes, filter ->
        val filtered = questions.filter { q ->
            (filter.showArchived || !q.isArchived) &&
                (filter.sectionId == null || q.sectionId == filter.sectionId) &&
                (filter.axisId == null || q.axisId == filter.axisId) &&
                (filter.type == null || q.questionType == filter.type) &&
                (filter.query.isBlank() ||
                    q.text.contains(filter.query, ignoreCase = true) ||
                    q.answer.contains(filter.query, ignoreCase = true) ||
                    q.category.contains(filter.query, ignoreCase = true) ||
                    (q.surahName?.contains(filter.query, ignoreCase = true) == true))
        }
        QuestionsListState(
            questions = questions,
            filteredQuestions = filtered,
            sections = sections,
            axes = axes,
            selectedSectionId = filter.sectionId,
            selectedAxisId = filter.axisId,
            selectedType = filter.type,
            showArchived = filter.showArchived,
            searchQuery = filter.query,
            isLoading = false
        )
    }.flowOn(Dispatchers.Default).stateIn(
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

    fun setType(type: QuestionType?) = filterState.update {
        it.copy(type = type)
    }

    fun toggleShowArchived() = filterState.update {
        it.copy(showArchived = !it.showArchived)
    }

    fun setQuery(query: String) = filterState.update {
        it.copy(query = query)
    }

    fun toggleArchive(question: Question) {
        val repo = questionRepository ?: return
        viewModelScope.launch {
            val next = !question.isArchived
            runCatching { repo.setArchived(question.id, next) }
                .onSuccess {
                    auditRepository?.log(
                        if (next) "ARCHIVE_QUESTION" else "RESTORE_QUESTION",
                        "question",
                        question.id.toString(),
                        if (next) "أرشفة سؤال #${question.id}" else "استعادة سؤال #${question.id}"
                    )
                    _events.send(
                        QuestionsListEvent.Info(if (next) "تمت أرشفة السؤال" else "تمت استعادة السؤال")
                    )
                }
                .onFailure { e ->
                    _events.send(QuestionsListEvent.Error(e.message ?: "تعذر تحديث حالة الأرشفة"))
                }
        }
    }

    fun delete(id: Int) {
        viewModelScope.launch {
            deleteQuestion(id)
                .onSuccess {
                    auditRepository?.log("DELETE_QUESTION", "question", id.toString(), "حذف سؤال #$id")
                    _events.send(QuestionsListEvent.Deleted)
                }
                .onFailure { err ->
                    _events.send(QuestionsListEvent.Error(err.message ?: "فشل حذف السؤال"))
                }
        }
    }
}
