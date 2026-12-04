package com.example.domain.usecase.question

import com.example.domain.model.Question
import com.example.domain.model.QuestionImport
import com.example.domain.repository.QuestionRepository
import kotlinx.coroutines.flow.Flow

class GetQuestionsUseCase(
    private val repository: QuestionRepository
) {
    operator fun invoke(sectionId: Int? = null): Flow<List<Question>> =
        if (sectionId == null) repository.observeAll()
        else repository.observeBySection(sectionId)
}

class GetQuestionUseCase(
    private val repository: QuestionRepository
) {
    operator fun invoke(id: Int): Flow<Question?> = repository.observeQuestion(id)
}

class AddQuestionUseCase(
    private val repository: QuestionRepository
) {
    suspend operator fun invoke(question: Question): Result<Long> = runCatching {
        require(question.text.isNotBlank()) { "نص السؤال مطلوب" }
        require(question.answer.isNotBlank()) { "الإجابة الصحيحة مطلوبة" }
        require(question.sectionId in 1..9) { "فقرة غير صالحة" }
        require(question.points > 0) { "النقاط يجب أن تكون موجبة" }
        repository.addQuestion(question)
    }
}

class UpdateQuestionUseCase(
    private val repository: QuestionRepository
) {
    suspend operator fun invoke(question: Question): Result<Unit> = runCatching {
        require(question.text.isNotBlank()) { "نص السؤال مطلوب" }
        require(question.answer.isNotBlank()) { "الإجابة الصحيحة مطلوبة" }
        require(question.sectionId in 1..9) { "فقرة غير صالحة" }
        require(question.points > 0) { "النقاط يجب أن تكون موجبة" }
        repository.updateQuestion(question)
    }
}

class DeleteQuestionUseCase(
    private val repository: QuestionRepository
) {
    suspend operator fun invoke(id: Int): Result<Unit> = runCatching {
        repository.deleteQuestion(id)
    }
}

class ImportQuestionsUseCase(
    private val repository: QuestionRepository
) {
    suspend operator fun invoke(items: List<QuestionImport>): Result<Int> = runCatching {
        require(items.isNotEmpty()) { "لا توجد أسئلة للاستيراد" }
        repository.importQuestions(items)
    }
}
