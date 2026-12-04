package com.example.domain.repository

import com.example.domain.model.AppSettings
import kotlinx.coroutines.flow.Flow

interface SettingsRepository {
    fun observeSettings(): Flow<AppSettings>
    suspend fun update(transform: (AppSettings) -> AppSettings)
    suspend fun resetSessionData(): Result<Unit>
    suspend fun setDarkTheme(enabled: Boolean)
    suspend fun setSoundEnabled(enabled: Boolean)
    suspend fun setDefaultTimerSeconds(seconds: Int)
}
