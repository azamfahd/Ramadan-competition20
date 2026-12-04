package com.example.data.mapper

import com.example.data.local.entity.ScoreTransactionEntity
import com.example.domain.model.ScoreTransaction

class ScoreTransactionMapper {
    fun toDomain(entity: ScoreTransactionEntity): ScoreTransaction =
        ScoreTransaction(
            id = entity.id,
            dayId = entity.dayId,
            sectionId = entity.sectionId,
            teamId = entity.teamId,
            contestantId = entity.contestantId,
            delta = entity.delta,
            reason = entity.reason,
            relatedAnswerId = entity.relatedAnswerId,
            isReversed = entity.isReversed,
            createdAt = entity.createdAt
        )

    fun toEntity(domain: ScoreTransaction): ScoreTransactionEntity =
        ScoreTransactionEntity(
            id = domain.id,
            dayId = domain.dayId,
            sectionId = domain.sectionId,
            teamId = domain.teamId,
            contestantId = domain.contestantId,
            delta = domain.delta,
            reason = domain.reason,
            relatedAnswerId = domain.relatedAnswerId,
            isReversed = domain.isReversed,
            createdAt = domain.createdAt
        )
}
