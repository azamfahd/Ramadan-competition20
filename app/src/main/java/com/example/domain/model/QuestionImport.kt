package com.example.domain.model

/**
 * سؤال مسودة يُستخدم أثناء الاستيراد قبل حفظه في قاعدة البيانات.
 */
data class QuestionImport(
    val sectionId: Int,
    val axisName: String?,
    val text: String,
    val correctAnswer: String,
    val difficulty: Int = 1,
    val points: Int = 1
)
