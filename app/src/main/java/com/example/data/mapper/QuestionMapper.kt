package com.example.data.mapper

import com.example.data.local.entity.QuestionEntity
import com.example.domain.model.Question
import com.example.domain.model.QuestionType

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
        isUsed = entity.isUsed,
        questionType = QuestionType.fromDb(entity.questionType),
        category = entity.category,
        correctOptionIndex = entity.correctOptionIndex,
        requiredLetter = entity.requiredLetter,
        surahName = entity.surahName,
        ayahNumber = entity.ayahNumber,
        explanation = entity.explanation,
        sourceReference = entity.sourceReference,
        isArchived = entity.isArchived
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
        isUsed = domain.isUsed,
        questionType = domain.questionType.name,
        category = domain.category,
        correctOptionIndex = domain.correctOptionIndex,
        requiredLetter = domain.requiredLetter,
        surahName = domain.surahName,
        ayahNumber = domain.ayahNumber,
        explanation = domain.explanation,
        sourceReference = domain.sourceReference,
        isArchived = domain.isArchived
    )
}
