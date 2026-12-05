package com.example.domain.usecase.session

import com.example.domain.repository.SessionRepository

class SubmitSection7ResultUseCase(private val repo: SessionRepository) {
    suspend operator fun invoke(
        dayId: Int,
        questionId: Int,
        teamId: Int,
        isCorrect: Boolean,
        pointsAwarded: Int,
        reason: String = "السؤال المشترك والسرعة"
    ): Result<Long> = runCatching {
        repo.submitSection7Result(dayId, questionId, teamId, isCorrect, pointsAwarded, reason)
    }
}

class SubmitSection8QuranResultUseCase(private val repo: SessionRepository) {
    suspend operator fun invoke(
        dayId: Int,
        questionId: Int,
        teamId: Int,
        isCorrect: Boolean,
        pointsAwarded: Int,
        reason: String = "الفقرة القرآنية"
    ): Result<Long> = runCatching {
        repo.submitSection8QuranResult(dayId, questionId, teamId, isCorrect, pointsAwarded, reason)
    }
}

class SubmitSection8TransferUseCase(private val repo: SessionRepository) {
    suspend operator fun invoke(
        dayId: Int,
        fromTeamId: Int,
        toTeamId: Int,
        points: Int,
        reason: String = "تحويل نقاط في الفقرة 8"
    ): Result<Long> = runCatching {
        repo.submitSection8Transfer(dayId, fromTeamId, toTeamId, points, reason)
    }
}

class SubmitSection9ResultUseCase(private val repo: SessionRepository) {
    suspend operator fun invoke(
        dayId: Int,
        questionId: Int,
        teamId: Int,
        isCorrect: Boolean,
        pointsAwarded: Int,
        reason: String = "الفقرة الختامية المفتوحة"
    ): Result<Long> = runCatching {
        repo.submitSection9Result(dayId, questionId, teamId, isCorrect, pointsAwarded, reason)
    }
}
