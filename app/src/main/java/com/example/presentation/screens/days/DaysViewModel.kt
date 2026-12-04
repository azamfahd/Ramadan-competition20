package com.example.presentation.screens.days

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.domain.model.Day
import com.example.domain.usecase.question.GetQuestionsUseCase
import com.example.domain.usecase.session.GetDaysUseCase
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

data class DaysUiState(
    val days: List<Day> = emptyList(),
    val questionCount: Int = 0,
    val hasQuestions: Boolean = true,
    val isLoading: Boolean = true
)

class DaysViewModel(
    getDays: GetDaysUseCase,
    getQuestions: GetQuestionsUseCase
) : ViewModel() {
    val uiState: StateFlow<DaysUiState> = combine(
        getDays(),
        getQuestions()
    ) { days, questions ->
        DaysUiState(
            days = days,
            questionCount = questions.size,
            hasQuestions = questions.isNotEmpty(),
            isLoading = false
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = DaysUiState()
    )
}
