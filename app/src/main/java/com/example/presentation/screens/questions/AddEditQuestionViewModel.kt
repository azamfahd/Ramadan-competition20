package com.example.presentation.screens.questions

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.domain.model.Axis
import com.example.domain.model.Day
import com.example.domain.model.Question
import com.example.domain.model.QuestionAssignment
import com.example.domain.model.QuestionCategories
import com.example.domain.model.QuestionType
import com.example.domain.model.Section
import com.example.domain.repository.AuditRepository
import com.example.domain.repository.PlannerRepository
import com.example.domain.usecase.axis.AddAxisUseCase
import com.example.domain.usecase.axis.GetAxesUseCase
import com.example.domain.usecase.question.AddQuestionUseCase
import com.example.domain.usecase.question.GetQuestionUseCase
import com.example.domain.usecase.question.GetQuestionsUseCase
import com.example.domain.usecase.question.UpdateQuestionUseCase
import com.example.domain.usecase.session.GetDaysUseCase
import com.example.domain.usecase.session.GetSectionsUseCase
import com.example.domain.util.ArabicTextNormalizer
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
    val questionType: QuestionType = QuestionType.DIRECT,
    val category: String = QuestionCategories.defaults.first(),
    val text: String = "",
    val answer: String = "",
    val options: List<String> = listOf("", "", "", ""),
    val correctOptionIndex: Int = 0,
    val requiredLetter: String = "",
    val surahName: String = "",
    val ayahNumber: String = "",
    val explanation: String = "",
    val sourceReference: String = "",
    val difficulty: Int = 1,
    val pointsText: String = "2",
    val axes: List<Axis> = emptyList(),
    val sections: List<Section> = emptyList(),
    val days: List<Day> = emptyList(),
    val selectedDayIds: Set<Int> = emptySet(),
    val assignAsReserve: Boolean = false,
    val isEditMode: Boolean = false,
    val isLoading: Boolean = false,
    val isSaving: Boolean = false,
    val textError: String? = null,
    val answerError: String? = null,
    val optionsError: String? = null,
    val duplicateWarning: String? = null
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
    private val addAxis: AddAxisUseCase,
    private val getQuestions: GetQuestionsUseCase? = null,
    private val auditRepository: AuditRepository? = null,
    private val plannerRepository: PlannerRepository? = null,
    private val getDays: GetDaysUseCase? = null
) : ViewModel() {

    private val isEditMode = questionId != null && questionId > 0
    private var existingQuestion: Question? = null
    private var existingBankQuestions: List<Question> = emptyList()
    private var pointsEditedByUser: Boolean = false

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
        if (getDays != null) {
            viewModelScope.launch {
                getDays().collect { days ->
                    _state.update { it.copy(days = days) }
                }
            }
        }
        if (getQuestions != null) {
            viewModelScope.launch {
                existingBankQuestions = runCatching { getQuestions().first() }.getOrDefault(emptyList())
            }
        }
        if (isEditMode && questionId != null) {
            viewModelScope.launch {
                val loaded = getQuestion(questionId).first()
                if (loaded != null) {
                    existingQuestion = loaded
                    val normalizedOptions = when {
                        loaded.options.size >= 2 -> loaded.options.take(6)
                        else -> (loaded.options + listOf("", "", "", "")).take(4)
                    }
                    val existingDays = runCatching {
                        plannerRepository?.observeAllAssignments()?.first()
                            ?.filter { it.questionId == questionId }
                            ?.map { it.dayId }
                            ?.toSet()
                    }.getOrNull().orEmpty()
                    _state.update {
                        it.copy(
                            selectedSectionIds = setOf(loaded.sectionId),
                            selectedDayIds = existingDays,
                            axisId = loaded.axisId,
                            questionType = loaded.questionType,
                            category = loaded.category,
                            text = loaded.text,
                            answer = loaded.answer,
                            options = normalizedOptions,
                            correctOptionIndex = (loaded.correctOptionIndex ?: 0)
                                .coerceIn(0, (normalizedOptions.lastIndex).coerceAtLeast(0)),
                            requiredLetter = loaded.requiredLetter.orEmpty(),
                            surahName = loaded.surahName.orEmpty(),
                            ayahNumber = loaded.ayahNumber.orEmpty(),
                            explanation = loaded.explanation.orEmpty(),
                            sourceReference = loaded.sourceReference.orEmpty(),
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

    fun toggleTargetDay(dayId: Int) {
        if (dayId !in 1..30) return
        _state.update { current ->
            val next = if (dayId in current.selectedDayIds) {
                current.selectedDayIds - dayId
            } else {
                current.selectedDayIds + dayId
            }
            current.copy(selectedDayIds = next)
        }
    }

    fun clearTargetDays() {
        _state.update { it.copy(selectedDayIds = emptySet(), assignAsReserve = false) }
    }

    fun onAssignAsReserveChange(isReserve: Boolean) {
        _state.update { it.copy(assignAsReserve = isReserve) }
    }

    fun toggleSectionSelection(id: Int) {
        _state.update { current ->
            val nextSet = if (isEditMode) {
                setOf(id)
            } else if (id in current.selectedSectionIds) {
                if (current.selectedSectionIds.size > 1) current.selectedSectionIds - id else current.selectedSectionIds
            } else {
                current.selectedSectionIds + id
            }
            val primarySec = nextSet.firstOrNull() ?: 1
            val suggestedType = when {
                !isEditMode && primarySec == 8 && nextSet.size == 1 -> QuestionType.QURAN
                !isEditMode && primarySec == 5 && nextSet.size == 1 -> QuestionType.TRUE_FALSE
                !isEditMode && primarySec == 6 && nextSet.size == 1 -> QuestionType.ORDERING
                !isEditMode && primarySec == 3 && nextSet.size == 1 -> QuestionType.GUESSING
                !isEditMode && primarySec == 7 && nextSet.size == 1 -> QuestionType.SHARED
                !isEditMode && primarySec == 9 && nextSet.size == 1 -> QuestionType.OPEN
                else -> current.questionType
            }
            current.copy(
                selectedSectionIds = nextSet,
                questionType = suggestedType,
                axisId = if (1 in nextSet) current.axisId else null,
                axisName = if (1 in nextSet) current.axisName else "",
                pointsText = if (!isEditMode && !pointsEditedByUser && nextSet.size == 1) {
                    defaultPoints(primarySec).toString()
                } else {
                    current.pointsText
                }
            )
        }
    }

    fun onQuestionTypeChange(type: QuestionType) {
        _state.update { current ->
            when (type) {
                QuestionType.TRUE_FALSE -> {
                    val idx = if (current.answer.trim() == "خطأ") 1 else 0
                    current.copy(
                        questionType = type,
                        options = listOf("صح", "خطأ", "", ""),
                        correctOptionIndex = idx,
                        answer = if (idx == 0) "صح" else "خطأ",
                        answerError = null,
                        optionsError = null
                    )
                }
                else -> current.copy(
                    questionType = type,
                    optionsError = null
                )
            }
        }
    }

    fun onCategoryChange(category: String) {
        _state.update { it.copy(category = category) }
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
        val dup = if (text.trim().length >= 8) {
            existingBankQuestions.firstOrNull {
                it.id != questionId && ArabicTextNormalizer.isNearDuplicate(text, it.text)
            }
        } else {
            null
        }
        val warning = dup?.let { "تنبيه: يوجد سؤال مشابه في الفقرة ${it.sectionId} (${it.text.take(40)}...)" }
        _state.update { it.copy(text = text, textError = null, duplicateWarning = warning) }
    }

    fun onAnswerChange(answer: String) {
        _state.update { it.copy(answer = answer, answerError = null) }
    }

    fun onOptionChange(index: Int, value: String) {
        _state.update { current ->
            if (index !in current.options.indices) return@update current
            val updated = current.options.toMutableList()
            updated[index] = value
            val syncedAnswer = if (current.questionType == QuestionType.MCQ && current.correctOptionIndex == index) {
                value
            } else {
                current.answer
            }
            current.copy(
                options = updated,
                answer = syncedAnswer,
                optionsError = null,
                answerError = null
            )
        }
    }

    fun onCorrectOptionIndexChange(index: Int) {
        _state.update { current ->
            if (index !in current.options.indices) return@update current
            val optText = current.options.getOrNull(index).orEmpty()
            val syncedAnswer = when (current.questionType) {
                QuestionType.TRUE_FALSE -> if (index == 0) "صح" else "خطأ"
                QuestionType.MCQ -> optText.ifBlank { current.answer }
                else -> current.answer
            }
            current.copy(
                correctOptionIndex = index,
                answer = syncedAnswer,
                answerError = null,
                optionsError = null
            )
        }
    }

    fun addMcqOption() {
        _state.update { current ->
            if (current.options.size >= 6) return@update current
            current.copy(options = current.options + "", optionsError = null)
        }
    }

    fun removeMcqOption(index: Int) {
        _state.update { current ->
            if (current.options.size <= 2 || index !in current.options.indices) return@update current
            val updated = current.options.toMutableList().apply { removeAt(index) }
            val nextCorrect = when {
                current.correctOptionIndex == index -> 0
                current.correctOptionIndex > index -> current.correctOptionIndex - 1
                else -> current.correctOptionIndex
            }.coerceIn(0, updated.lastIndex)
            val syncedAnswer = if (current.questionType == QuestionType.MCQ) {
                updated.getOrNull(nextCorrect).orEmpty().ifBlank { current.answer }
            } else {
                current.answer
            }
            current.copy(
                options = updated,
                correctOptionIndex = nextCorrect,
                answer = syncedAnswer,
                optionsError = null
            )
        }
    }

    fun onRequiredLetterChange(value: String) {
        _state.update { it.copy(requiredLetter = value.take(2)) }
    }

    fun onSurahNameChange(value: String) {
        _state.update { it.copy(surahName = value) }
    }

    fun onAyahNumberChange(value: String) {
        _state.update { it.copy(ayahNumber = value.filter { ch -> ch.isDigit() || ch == '-' }) }
    }

    fun onExplanationChange(value: String) {
        _state.update { it.copy(explanation = value) }
    }

    fun onSourceReferenceChange(value: String) {
        _state.update { it.copy(sourceReference = value) }
    }

    fun onDifficultyChange(difficulty: Int) {
        _state.update { it.copy(difficulty = difficulty.coerceIn(1, 3)) }
    }

    fun onPointsChange(raw: String) {
        pointsEditedByUser = true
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

        val cleanedOptions: List<String> = when (s.questionType) {
            QuestionType.MCQ -> s.options.map { it.trim() }.filter { it.isNotBlank() }
            QuestionType.TRUE_FALSE -> listOf("صح", "خطأ")
            else -> s.options.map { it.trim() }.filter { it.isNotBlank() }
        }

        val resolvedCorrectIndex: Int? = when (s.questionType) {
            QuestionType.MCQ -> {
                if (cleanedOptions.size < 2) {
                    _state.update { it.copy(optionsError = "أدخل خيارين على الأقل للاختيار من متعدد") }
                    hasError = true
                    null
                } else {
                    val rawPicked = s.options.getOrNull(s.correctOptionIndex)?.trim().orEmpty()
                    val idxInCleaned = cleanedOptions.indexOfFirst { it == rawPicked }
                    if (idxInCleaned >= 0) idxInCleaned else 0
                }
            }
            QuestionType.TRUE_FALSE -> s.correctOptionIndex.coerceIn(0, 1)
            else -> if (cleanedOptions.isNotEmpty()) s.correctOptionIndex.coerceIn(0, cleanedOptions.lastIndex) else null
        }

        val finalAnswer = when (s.questionType) {
            QuestionType.MCQ -> {
                if (resolvedCorrectIndex != null && resolvedCorrectIndex in cleanedOptions.indices) {
                    cleanedOptions[resolvedCorrectIndex]
                } else {
                    s.answer.trim()
                }
            }
            QuestionType.TRUE_FALSE -> if (resolvedCorrectIndex == 1) "خطأ" else "صح"
            else -> s.answer.trim()
        }

        if (finalAnswer.isBlank()) {
            _state.update { it.copy(answerError = "الإجابة الصحيحة مطلوبة") }
            hasError = true
        }
        if (hasError) return

        val primarySec = s.selectedSectionIds.firstOrNull() ?: 1
        val explicitPoints = s.pointsText.toIntOrNull()?.coerceAtLeast(1)
        val points = explicitPoints ?: defaultPoints(primarySec)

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
                        answer = finalAnswer,
                        options = cleanedOptions,
                        correctOptionIndex = resolvedCorrectIndex,
                        questionType = s.questionType,
                        category = s.category,
                        requiredLetter = s.requiredLetter.trim().ifBlank { null },
                        surahName = s.surahName.trim().ifBlank { null },
                        ayahNumber = s.ayahNumber.trim().ifBlank { null },
                        explanation = s.explanation.trim().ifBlank { null },
                        sourceReference = s.sourceReference.trim().ifBlank { null },
                        difficulty = s.difficulty,
                        points = points,
                        isUsed = base?.isUsed ?: false,
                        isArchived = base?.isArchived ?: false
                    )
                )
                _state.update { it.copy(isSaving = false) }
                updateRes
                    .onSuccess {
                        if (plannerRepository != null && s.selectedDayIds.isNotEmpty()) {
                            val batch = s.selectedDayIds.map { dId ->
                                QuestionAssignment(
                                    dayId = dId,
                                    sectionId = primarySec,
                                    questionId = questionId,
                                    isReserve = s.assignAsReserve
                                )
                            }
                            runCatching { plannerRepository.assignBatch(batch) }
                        }
                        auditRepository?.log("UPDATE_QUESTION", "question", questionId.toString(), "تعديل سؤال (${s.questionType.labelAr})")
                        _events.send(QuestionFormEvent.Saved)
                    }
                    .onFailure { err -> _events.send(QuestionFormEvent.Error(err.message ?: "تعذر حفظ السؤال")) }
            } else {
                var allSuccess = true
                var lastErr: String? = null
                val createdAssignments = mutableListOf<QuestionAssignment>()
                for (secId in s.selectedSectionIds) {
                    val secPoints = if (pointsEditedByUser && explicitPoints != null) explicitPoints else defaultPoints(secId)
                    val res = addQuestion(
                        Question(
                            sectionId = secId,
                            axisId = if (secId == 1) finalAxisId else null,
                            text = s.text.trim(),
                            answer = finalAnswer,
                            options = cleanedOptions,
                            correctOptionIndex = resolvedCorrectIndex,
                            questionType = s.questionType,
                            category = s.category,
                            requiredLetter = s.requiredLetter.trim().ifBlank { null },
                            surahName = s.surahName.trim().ifBlank { null },
                            ayahNumber = s.ayahNumber.trim().ifBlank { null },
                            explanation = s.explanation.trim().ifBlank { null },
                            sourceReference = s.sourceReference.trim().ifBlank { null },
                            difficulty = s.difficulty,
                            points = secPoints
                        )
                    )
                    res.onSuccess { newId ->
                        val qId = newId.toInt()
                        if (qId > 0 && s.selectedDayIds.isNotEmpty()) {
                            s.selectedDayIds.forEach { dayId ->
                                createdAssignments += QuestionAssignment(
                                    dayId = dayId,
                                    sectionId = secId,
                                    questionId = qId,
                                    isReserve = s.assignAsReserve
                                )
                            }
                        }
                    }.onFailure { err ->
                        allSuccess = false
                        lastErr = err.message
                    }
                }
                if (createdAssignments.isNotEmpty() && plannerRepository != null) {
                    runCatching { plannerRepository.assignBatch(createdAssignments) }
                }
                _state.update { it.copy(isSaving = false) }
                if (allSuccess) {
                    auditRepository?.log(
                        "ADD_QUESTION",
                        "question",
                        s.selectedSectionIds.joinToString(","),
                        "إضافة سؤال (${s.questionType.labelAr}) للفقرات ${s.selectedSectionIds.joinToString()}"
                    )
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
        8 -> 3
        9 -> 10
        else -> 1
    }
}
