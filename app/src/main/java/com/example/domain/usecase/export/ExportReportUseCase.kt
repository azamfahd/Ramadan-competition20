package com.example.domain.usecase.export

import com.example.domain.model.ExportFormat
import com.example.domain.repository.ExportRepository

class ExportReportUseCase(
    private val repo: ExportRepository
) {
    suspend operator fun invoke(format: ExportFormat): Result<String> =
        repo.exportFullReport(format)
}
