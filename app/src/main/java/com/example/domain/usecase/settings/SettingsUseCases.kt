package com.example.domain.usecase.settings

import com.example.domain.model.AppSettings
import com.example.domain.repository.SettingsRepository
import kotlinx.coroutines.flow.Flow

class GetSettingsUseCase(private val repo: SettingsRepository) {
    operator fun invoke(): Flow<AppSettings> = repo.observeSettings()
}

class UpdateSettingsUseCase(private val repo: SettingsRepository) {
    suspend operator fun invoke(transform: (AppSettings) -> AppSettings): Result<Unit> = runCatching {
        repo.update(transform)
    }
}

class ResetSessionDataUseCase(private val repo: SettingsRepository) {
    suspend operator fun invoke(): Result<Unit> = repo.resetSessionData()
}
