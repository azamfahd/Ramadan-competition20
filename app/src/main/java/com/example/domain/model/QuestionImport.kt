package com.example.domain.model

/**
 * سؤال مسودة يُستخدم أثناء الاستيراد الذكي قبل حفظه وتوزيعه في قاعدة البيانات.
 */
data class QuestionImport(
    val sectionId: Int,
    val axisName: String? = null,
    val text: String,
    val correctAnswer: String,
    val difficulty: Int = 1,
    val points: Int = 1,
    val questionType: QuestionType = QuestionType.DIRECT,
    val category: String = "منوعات",
    val options: List<String> = emptyList(),
    val correctOptionIndex: Int? = null,
    val requiredLetter: String? = null,
    val surahName: String? = null,
    val ayahNumber: String? = null,
    val explanation: String? = null,
    val sourceReference: String? = null,
    val targetDayId: Int? = null
)
