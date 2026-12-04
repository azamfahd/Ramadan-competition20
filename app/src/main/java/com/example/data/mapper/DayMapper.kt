package com.example.data.mapper

import com.example.data.local.entity.DayEntity
import com.example.domain.model.Day
import com.example.domain.model.DayStatus

class DayMapper {
    fun toDomain(entity: DayEntity): Day = Day(
        id = entity.id,
        title = entity.title,
        status = DayStatus.fromDb(entity.status),
        currentSection = entity.currentSection,
        sessionAxisId = entity.sessionAxisId,
        startedAt = entity.startedAt,
        finishedAt = entity.finishedAt
    )

    fun toEntity(domain: Day): DayEntity = DayEntity(
        id = domain.id,
        title = domain.title,
        status = domain.status.dbValue,
        currentSection = domain.currentSection,
        sessionAxisId = domain.sessionAxisId,
        startedAt = domain.startedAt,
        finishedAt = domain.finishedAt
    )
}
