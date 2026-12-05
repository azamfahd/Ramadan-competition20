package com.example.domain.repository

import com.example.domain.model.QuestionAssignment
import kotlinx.coroutines.flow.Flow

interface PlannerRepository {
    fun observeAllAssignments(): Flow<List<QuestionAssignment>>
    fun observeDayAssignments(dayId: Int): Flow<List<QuestionAssignment>>
    suspend fun assignQuestion(
        dayId: Int,
        sectionId: Int,
        questionId: Int,
        isReserve: Boolean = false
    )
    suspend fun assignBatch(assignments: List<QuestionAssignment>): Int
    suspend fun removeAssignment(dayId: Int, sectionId: Int, questionId: Int)
    suspend fun clearDay(dayId: Int)
    suspend fun autoDistributeQuestions(
        targetDays: List<Int>,
        questionsPerDay: Int,
        fixedSectionId: Int? = null,
        includeReserve: Boolean = false
    ): Int
}
