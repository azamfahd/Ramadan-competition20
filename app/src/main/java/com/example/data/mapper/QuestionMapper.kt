package com.example.data.mapper

import com.example.data.local.entity.QuestionEntity
import com.example.domain.model.Question

class QuestionMapper {
    fun toDomain(entity: QuestionEntity): Question = Question(
        id = entity.id,
        sectionId = entity.sectionId,
        axisId = entity.axisId,
        text = entity.text,
        answer = entity.answer,
        options = entity.options,
        difficulty = entity.difficulty,
        points = entity.points,
        isUsed = entity.isUsed
    )

    fun toEntity(domain: Question): QuestionEntity = QuestionEntity(
        id = domain.id,
        sectionId = domain.sectionId,
        axisId = domain.axisId,
        text = domain.text,
        answer = domain.answer,
        options = domain.options,
        difficulty = domain.difficulty,
        points = domain.points,
        isUsed = domain.isUsed
    )
}
