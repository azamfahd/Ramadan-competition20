package com.example.data.repository

import androidx.room.withTransaction
import com.example.data.local.dao.QuestionAssignmentDao
import com.example.data.local.dao.QuestionDao
import com.example.data.local.db.AppDatabase
import com.example.data.local.entity.QuestionAssignmentEntity
import com.example.domain.model.QuestionAssignment
import com.example.domain.repository.PlannerRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

class PlannerRepositoryImpl(
    private val db: AppDatabase,
    private val assignmentDao: QuestionAssignmentDao,
    private val questionDao: QuestionDao
) : PlannerRepository {

    override fun observeAllAssignments(): Flow<List<QuestionAssignment>> =
        assignmentDao.observeAll().map { list -> list.map { it.toDomain() } }

    override fun observeDayAssignments(dayId: Int): Flow<List<QuestionAssignment>> =
        assignmentDao.observeByDay(dayId).map { list -> list.map { it.toDomain() } }

    override suspend fun assignQuestion(
        dayId: Int,
        sectionId: Int,
        questionId: Int,
        isReserve: Boolean
    ) {
        val currentCount = assignmentDao.getByDayAndSection(dayId, sectionId).size
        assignmentDao.insert(
            QuestionAssignmentEntity(
                dayId = dayId,
                sectionId = sectionId,
                questionId = questionId,
                sequenceOrder = currentCount + 1,
                isReserve = isReserve
            )
        )
    }

    override suspend fun assignBatch(assignments: List<QuestionAssignment>): Int {
        if (assignments.isEmpty()) return 0
        return db.withTransaction {
            val entities = assignments.mapIndexed { idx, a ->
                QuestionAssignmentEntity(
                    dayId = a.dayId,
                    sectionId = a.sectionId,
                    questionId = a.questionId,
                    sequenceOrder = if (a.sequenceOrder > 0) a.sequenceOrder else idx + 1,
                    isReserve = a.isReserve
                )
            }
            assignmentDao.insertAll(entities).count { it > 0L }
        }
    }

    override suspend fun removeAssignment(dayId: Int, sectionId: Int, questionId: Int) {
        assignmentDao.deleteByComposite(dayId, sectionId, questionId)
    }

    override suspend fun clearDay(dayId: Int) {
        assignmentDao.clearDay(dayId)
    }

    override suspend fun autoDistributeQuestions(
        targetDays: List<Int>,
        questionsPerDay: Int,
        fixedSectionId: Int?,
        includeReserve: Boolean
    ): Int {
        if (targetDays.isEmpty() || questionsPerDay <= 0) return 0
        return db.withTransaction {
            val allQuestions = questionDao.observeAll().first()
                .filter { !it.isArchived }
                .filter { fixedSectionId == null || it.sectionId == fixedSectionId }
            if (allQuestions.isEmpty()) return@withTransaction 0

            val existing = assignmentDao.observeAll().first()
            val alreadyAssignedIds = existing.map { it.questionId }.toMutableSet()
            val existingPerDayCount = existing.groupingBy { it.dayId }.eachCount().toMutableMap()
            val existingKeys = existing.map { Triple(it.dayId, it.sectionId, it.questionId) }.toMutableSet()

            // Prefer unassigned questions first, then fall back to remaining if pool is smaller
            val unassignedPool = allQuestions.filter { it.id !in alreadyAssignedIds }
            val orderedPool = (unassignedPool + allQuestions.filter { it.id in alreadyAssignedIds })
                .distinctBy { it.id }

            val toInsert = mutableListOf<QuestionAssignmentEntity>()
            var poolIndex = 0
            val maxCycles = orderedPool.size * 2

            for (dayId in targetDays.sorted()) {
                var currentDayCount = existingPerDayCount[dayId] ?: 0
                var attempts = 0
                while (currentDayCount < questionsPerDay && attempts < maxCycles && orderedPool.isNotEmpty()) {
                    val q = orderedPool[poolIndex % orderedPool.size]
                    poolIndex++
                    attempts++
                    val secId = fixedSectionId ?: q.sectionId
                    val key = Triple(dayId, secId, q.id)
                    if (key !in existingKeys && (q.id !in alreadyAssignedIds || unassignedPool.isEmpty())) {
                        existingKeys += key
                        alreadyAssignedIds += q.id
                        currentDayCount++
                        existingPerDayCount[dayId] = currentDayCount
                        toInsert += QuestionAssignmentEntity(
                            dayId = dayId,
                            sectionId = secId,
                            questionId = q.id,
                            sequenceOrder = currentDayCount,
                            isReserve = includeReserve && currentDayCount == questionsPerDay
                        )
                    }
                }
            }

            if (toInsert.isEmpty()) 0
            else assignmentDao.insertAll(toInsert).count { it > 0L }
        }
    }

    private fun QuestionAssignmentEntity.toDomain() = QuestionAssignment(
        id = id,
        dayId = dayId,
        sectionId = sectionId,
        questionId = questionId,
        sequenceOrder = sequenceOrder,
        isReserve = isReserve
    )
}
