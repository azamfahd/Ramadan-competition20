package com.example.data.mapper

import com.example.data.local.entity.SessionAnswerEntity
import com.example.domain.model.SessionAnswer

class SessionAnswerMapper {
    fun toDomain(entity: SessionAnswerEntity): SessionAnswer = SessionAnswer(
        id = entity.id,
        dayId = entity.dayId,
        sectionId = entity.sectionId,
        questionId = entity.questionId,
        teamId = entity.teamId,
        contestantId = entity.contestantId,
        isCorrect = entity.isCorrect,
        pointsAwarded = entity.pointsAwarded,
        createdAt = entity.createdAt
    )

    fun toEntity(domain: SessionAnswer): SessionAnswerEntity = SessionAnswerEntity(
        id = domain.id,
        dayId = domain.dayId,
        sectionId = domain.sectionId,
        questionId = domain.questionId,
        teamId = domain.teamId,
        contestantId = domain.contestantId,
        isCorrect = domain.isCorrect,
        pointsAwarded = domain.pointsAwarded,
        createdAt = domain.createdAt
    )
}
