package com.example.presentation.screens.results

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.domain.model.AnalyticsSummary
import com.example.domain.repository.AnalyticsRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

data class AnalyticsUiState(
    val summary: AnalyticsSummary = AnalyticsSummary(),
    val isLoading: Boolean = true
)

class AnalyticsViewModel(
    analyticsRepository: AnalyticsRepository
) : ViewModel() {
    val uiState: StateFlow<AnalyticsUiState> = analyticsRepository.observeAnalytics()
        .map { AnalyticsUiState(summary = it, isLoading = false) }
        .flowOn(Dispatchers.Default)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = AnalyticsUiState()
        )
}
