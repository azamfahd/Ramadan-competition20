package com.example.domain.usecase.backup

import com.example.domain.repository.BackupRepository

class BackupDatabaseUseCase(private val repo: BackupRepository) {
    suspend operator fun invoke(): Result<String> = repo.backup()
}

class RestoreDatabaseUseCase(private val repo: BackupRepository) {
    suspend operator fun invoke(uriString: String): Result<Unit> = repo.restore(uriString)
}
