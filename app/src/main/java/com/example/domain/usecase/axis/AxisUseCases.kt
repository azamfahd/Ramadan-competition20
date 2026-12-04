package com.example.domain.usecase.axis

import com.example.domain.model.Axis
import com.example.domain.repository.AxisRepository
import kotlinx.coroutines.flow.Flow

class GetAxesUseCase(
    private val repository: AxisRepository
) {
    operator fun invoke(): Flow<List<Axis>> = repository.observeAxes()
}

class AddAxisUseCase(
    private val repository: AxisRepository
) {
    suspend operator fun invoke(name: String, sectionId: Int = 1): Result<Long> = runCatching {
        val trimmed = name.trim()
        require(trimmed.isNotBlank()) { "اسم المحور مطلوب" }
        val existing = repository.findByName(trimmed)
        existing?.id?.toLong() ?: repository.addAxis(Axis(name = trimmed, sectionId = sectionId))
    }
}
