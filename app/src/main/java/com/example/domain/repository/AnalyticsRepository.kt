package com.example.domain.repository

import com.example.domain.model.AnalyticsSummary
import kotlinx.coroutines.flow.Flow

interface AnalyticsRepository {
    fun observeAnalytics(): Flow<AnalyticsSummary>
}
