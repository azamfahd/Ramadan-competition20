package com.example.domain.scoring

import com.example.domain.model.ScoreEvent
import com.example.domain.model.ScoreResult

/**
 * محرك النقاط — الواجهة الرسمية لتعديل النقاط.
 * يدير العمليات الكتابية فقط داخل معاملة ذرية واحدة؛ بينما القراءة عبر ScoreRepository.
 */
interface ScoreEngine {
    suspend fun apply(event: ScoreEvent): ScoreResult
    suspend fun reverse(
        transactionId: Long,
        reason: String = "تراجع يدوي"
    ): ScoreResult
}
