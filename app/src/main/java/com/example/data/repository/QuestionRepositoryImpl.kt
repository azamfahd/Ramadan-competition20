package com.example.data.repository

import androidx.room.withTransaction
import com.example.data.local.dao.AxisDao
import com.example.data.local.dao.QuestionDao
import com.example.data.local.db.AppDatabase
import com.example.data.local.entity.AxisEntity
import com.example.data.local.entity.QuestionEntity
import com.example.data.mapper.AxisMapper
import com.example.data.mapper.QuestionMapper
import com.example.domain.model.Axis
import com.example.domain.model.Question
import com.example.domain.model.QuestionImport
import com.example.domain.repository.QuestionRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class QuestionRepositoryImpl(
    private val db: AppDatabase,
    private val questionDao: QuestionDao,
    private val axisDao: AxisDao,
    private val mapper: QuestionMapper,
    private val axisMapper: AxisMapper
) : QuestionRepository {

    override fun observeAll(): Flow<List<Question>> =
        questionDao.observeAll().map { list -> list.map(mapper::toDomain) }

    override fun observeAllIncludingArchived(): Flow<List<Question>> =
        questionDao.observeAllIncludingArchived().map { list -> list.map(mapper::toDomain) }

    override fun observeBySection(sectionId: Int): Flow<List<Question>> =
        questionDao.observeBySection(sectionId).map { list -> list.map(mapper::toDomain) }

    override fun observeQuestion(id: Int): Flow<Question?> =
        questionDao.observeById(id).map { it?.let(mapper::toDomain) }

    override fun observeAxesBySection(sectionId: Int): Flow<List<Axis>> =
        axisDao.observeBySection(sectionId).map { list -> list.map(axisMapper::toDomain) }

    override suspend fun getQuestion(id: Int): Question? =
        questionDao.getById(id)?.let(mapper::toDomain)

    override suspend fun getExistingTexts(): List<String> =
        questionDao.getAllTexts()

    override suspend fun addQuestion(question: Question): Long =
        questionDao.insert(mapper.toEntity(question))

    override suspend fun updateQuestion(question: Question) =
        questionDao.update(mapper.toEntity(question))

    override suspend fun deleteQuestion(id: Int) =
        questionDao.deleteById(id)

    override suspend fun setArchived(id: Int, archived: Boolean) =
        questionDao.setArchived(id, archived)

    override suspend fun countBySection(sectionId: Int): Int =
        questionDao.countBySection(sectionId)

    override suspend fun markQuestionUsed(id: Int, used: Boolean) =
        questionDao.markUsed(id, used)

    override suspend fun importQuestions(items: List<QuestionImport>): Int =
        importQuestionsAndReturnIds(items).size

    override suspend fun importQuestionsAndReturnIds(items: List<QuestionImport>): List<Pair<QuestionImport, Int>> {
        return db.withTransaction {
            val axisCache = mutableMapOf<String, Int>()

            val entities = items.map { item ->
                val axisId = if (item.sectionId == 1) {
                    item.axisName
                        ?.trim()
                        ?.takeIf { it.isNotEmpty() }
                        ?.let { name ->
                            val key = name.lowercase()
                            axisCache[key] ?: run {
                                val existing = axisDao.findByName(name)
                                val id = existing?.id
                                    ?: axisDao.insert(
                                        AxisEntity(name = name, sectionId = item.sectionId)
                                    ).toInt()
                                axisCache[key] = id
                                id
                            }
                        }
                } else {
                    null
                }

                QuestionEntity(
                    sectionId = item.sectionId,
                    axisId = axisId,
                    text = item.text,
                    answer = item.correctAnswer,
                    options = item.options,
                    difficulty = item.difficulty,
                    points = item.points,
                    questionType = item.questionType.name,
                    category = item.category,
                    correctOptionIndex = item.correctOptionIndex,
                    requiredLetter = item.requiredLetter,
                    surahName = item.surahName,
                    ayahNumber = item.ayahNumber,
                    explanation = item.explanation,
                    sourceReference = item.sourceReference
                )
            }

            val insertedIds = questionDao.insertAll(entities)
            items.zip(insertedIds.map { it.toInt() })
        }
    }
}
