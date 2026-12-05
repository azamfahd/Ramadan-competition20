package com.example.domain.repository

import com.example.domain.model.Axis
import com.example.domain.model.Question
import com.example.domain.model.QuestionImport
import kotlinx.coroutines.flow.Flow

interface QuestionRepository {
    fun observeAll(): Flow<List<Question>>
    fun observeAllIncludingArchived(): Flow<List<Question>>
    fun observeBySection(sectionId: Int): Flow<List<Question>>
    fun observeQuestion(id: Int): Flow<Question?>
    fun observeAxesBySection(sectionId: Int): Flow<List<Axis>>
    suspend fun getQuestion(id: Int): Question?
    suspend fun getExistingTexts(): List<String>
    suspend fun addQuestion(question: Question): Long
    suspend fun updateQuestion(question: Question)
    suspend fun deleteQuestion(id: Int)
    suspend fun setArchived(id: Int, archived: Boolean)
    suspend fun countBySection(sectionId: Int): Int
    suspend fun markQuestionUsed(id: Int, used: Boolean)
    suspend fun importQuestions(items: List<QuestionImport>): Int
    suspend fun importQuestionsAndReturnIds(items: List<QuestionImport>): List<Pair<QuestionImport, Int>>
}
