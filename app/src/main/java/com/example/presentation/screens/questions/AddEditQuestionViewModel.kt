package com.example.presentation.screens.questions

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.domain.model.Axis
import com.example.domain.model.Question
import com.example.domain.model.Section
import com.example.domain.usecase.axis.AddAxisUseCase
import com.example.domain.usecase.axis.GetAxesUseCase
import com.example.domain.usecase.question.AddQuestionUseCase
import com.example.domain.usecase.question.GetQuestionUseCase
import com.example.domain.usecase.question.UpdateQuestionUseCase
import com.example.domain.usecase.session.GetSectionsUseCase
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class QuestionFormState(
    val selectedSectionIds: Set<Int> = setOf(1),
    val axisId: Int? = null,
    val axisName: String = "",
    val text: String = "",
    val answer: String = "",
    val difficulty: Int = 1,
    val pointsText: String = "2",
    val axes: List<Axis> = emptyList(),
    val sections: List<Section> = emptyList(),
    val isEditMode: Boolean = false,
    val isLoading: Boolean = false,
    val isSaving: Boolean = false,
    val textError: String? = null,
    val answerError: String? = null
)

sealed interface QuestionFormEvent {
    data object Saved : QuestionFormEvent
    data class Error(val message: String) : QuestionFormEvent
}

class AddEditQuestionViewModel(
    private val questionId: Int?,
    private val getQuestion: GetQuestionUseCase,
    private val getAxes: GetAxesUseCase,
    private val getSections: GetSectionsUseCase,
    private val addQuestion: AddQuestionUseCase,
    private val updateQuestion: UpdateQuestionUseCase,
    private val addAxis: AddAxisUseCase
) : ViewModel() {

    private val isEditMode = questionId != null && questionId > 0
    private var existingQuestion: Question? = null

    private val _state = MutableStateFlow(
        QuestionFormState(
            isEditMode = isEditMode,
            isLoading = isEditMode
        )
    )
    val state: StateFlow<QuestionFormState> = _state.asStateFlow()

    private val _events = Channel<QuestionFormEvent>(Channel.BUFFERED)
    val events = _events.receiveAsFlow()

    init {
        viewModelScope.launch {
            getAxes().collect { axes ->
                _state.update { it.copy(axes = axes) }
            }
        }
        viewModelScope.launch {
            getSections().collect { sections ->
                _state.update { it.copy(sections = sections) }
            }
        }
        if (isEditMode && questionId != null) {
            viewModelScope.launch {
                val loaded = getQuestion(questionId).first()
                if (loaded != null) {
                    existingQuestion = loaded
                    _state.update {
                        it.copy(
                            selectedSectionIds = setOf(loaded.sectionId),
                            axisId = loaded.axisId,
                            text = loaded.text,
                            answer = loaded.answer,
                            difficulty = loaded.difficulty,
                            pointsText = loaded.points.toString(),
                            isLoading = false
                        )
                    }
                } else {
                    _state.update { it.copy(isLoading = false) }
                    _events.send(QuestionFormEvent.Error("السؤال غير موجود"))
                }
            }
        }
    }

    fun toggleSectionSelection(id: Int) {
        _state.update { current ->
            val nextSet = if (id in current.selectedSectionIds) {
                if (current.selectedSectionIds.size > 1) current.selectedSectionIds - id else current.selectedSectionIds
            } else {
                current.selectedSectionIds + id
            }
            val primarySec = nextSet.firstOrNull() ?: 1
            current.copy(
                selectedSectionIds = nextSet,
                axisId = if (1 in nextSet) current.axisId else null,
                axisName = if (1 in nextSet) current.axisName else "",
                pointsText = if (!isEditMode && nextSet.size == 1) defaultPoints(primarySec).toString() else current.pointsText
            )
        }
    }

    fun onAxisChange(id: Int?) {
        _state.update {
            it.copy(
                axisId = if (it.axisId == id) null else id,
                axisName = ""
            )
        }
    }

    fun onAxisNameChange(name: String) {
        _state.update { it.copy(axisName = name, axisId = null) }
    }

    fun onTextChange(text: String) {
        _state.update { it.copy(text = text, textError = null) }
    }

    fun onAnswerChange(answer: String) {
        _state.update { it.copy(answer = answer, answerError = null) }
    }

    fun onDifficultyChange(difficulty: Int) {
        _state.update { it.copy(difficulty = difficulty.coerceIn(1, 3)) }
    }

    fun onPointsChange(raw: String) {
        val digits = raw.filter { it.isDigit() }
        _state.update { it.copy(pointsText = digits) }
    }

    fun save() {
        val s = _state.value
        var hasError = false
        if (s.text.isBlank()) {
            _state.update { it.copy(textError = "نص السؤال مطلوب") }
            hasError = true
        }
        if (s.answer.isBlank()) {
            _state.update { it.copy(answerError = "الإجابة الصحيحة مطلوبة") }
            hasError = true
        }
        if (hasError) return

        val primarySec = s.selectedSectionIds.firstOrNull() ?: 1
        val points = (s.pointsText.toIntOrNull() ?: defaultPoints(primarySec)).coerceAtLeast(1)

        _state.update { it.copy(isSaving = true) }

        viewModelScope.launch {
            val finalAxisId: Int? = when {
                1 !in s.selectedSectionIds -> null
                s.axisId != null -> s.axisId
                s.axisName.isNotBlank() -> {
                    val axisResult = addAxis(s.axisName, sectionId = 1)
                    if (axisResult.isFailure) {
                        _state.update { it.copy(isSaving = false) }
                        _events.send(
                            QuestionFormEvent.Error(
                                axisResult.exceptionOrNull()?.message ?: "تعذر حفظ المحور"
                            )
                        )
                        return@launch
                    }
                    axisResult.getOrNull()?.toInt()
                }
                else -> null
            }

            if (isEditMode && questionId != null) {
                val base = existingQuestion
                val updateRes = updateQuestion(
                    Question(
                        id = questionId,
                        sectionId = primarySec,
                        axisId = finalAxisId,
                        text = s.text.trim(),
                        answer = s.answer.trim(),
                        options = base?.options ?: emptyList(),
                        difficulty = s.difficulty,
                        points = points,
                        isUsed = base?.isUsed ?: false
                    )
                )
                _state.update { it.copy(isSaving = false) }
                updateRes
                    .onSuccess { _events.send(QuestionFormEvent.Saved) }
                    .onFailure { err -> _events.send(QuestionFormEvent.Error(err.message ?: "تعذر حفظ السؤال")) }
            } else {
                var allSuccess = true
                var lastErr: String? = null
                for (secId in s.selectedSectionIds) {
                    val res = addQuestion(
                        Question(
                            sectionId = secId,
                            axisId = if (secId == 1) finalAxisId else null,
                            text = s.text.trim(),
                            answer = s.answer.trim(),
                            difficulty = s.difficulty,
                            points = defaultPoints(secId)
                        )
                    )
                    if (res.isFailure) {
                        allSuccess = false
                        lastErr = res.exceptionOrNull()?.message
                    }
                }
                _state.update { it.copy(isSaving = false) }
                if (allSuccess) {
                    _events.send(QuestionFormEvent.Saved)
                } else {
                    _events.send(QuestionFormEvent.Error(lastErr ?: "تعذر حفظ بعض الأسئلة"))
                }
            }
        }
    }

    private fun defaultPoints(sectionId: Int): Int = when (sectionId) {
        1 -> 2
        2 -> 1
        3 -> 3
        4 -> 5
        5 -> 1
        6 -> 5
        7 -> 2
        9 -> 10
        else -> 1
    }
}
