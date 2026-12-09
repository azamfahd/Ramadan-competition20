package com.example.domain.repository

import com.example.domain.model.OrderSubmission
import com.example.domain.model.SessionAnswer
import kotlinx.coroutines.flow.Flow

interface SessionRepository {
    fun observeAnswersByDay(dayId: Int): Flow<List<SessionAnswer>>
    fun observeAnswersByDayAndSection(dayId: Int, sectionId: Int): Flow<List<SessionAnswer>>
    suspend fun getLastAnswer(dayId: Int): SessionAnswer?
    suspend fun getAnsweredContestantsInSection2(dayId: Int): Set<Int>
    suspend fun recordAnswer(answer: SessionAnswer): Long
    suspend fun submitAnswerWithScore(
        dayId: Int,
        sectionId: Int,
        questionId: Int,
        contestantId: Int?,
        teamId: Int?,
        isCorrect: Boolean,
        points: Int,
        penalty: Int,
        reason: String
    ): Long
    suspend fun submitSection3Answer(
        dayId: Int,
        questionId: Int,
        answeringTeamId: Int,
        otherTeamId: Int,
        isCorrect: Boolean
    ): Long
    suspend fun submitSection4Answer(
        dayId: Int,
        questionId: Int,
        teamId: Int,
        isCorrect: Boolean
    ): Long
    suspend fun submitSection4Round(
        dayId: Int,
        questionId: Int,
        teamId: Int,
        isCorrect: Boolean,
        correctPoints: Int,
        wrongPenalty: Int
    ): Long
    suspend fun submitSection5Batch(
        dayId: Int,
        teamId: Int,
        answers: Map<Int, Boolean>,
        contestantId: Int? = null
    ): Int
    suspend fun submitSection6Result(
        dayId: Int,
        questionId: Int,
        firstTeamId: Int,
        firstCorrect: Boolean,
        secondTeamId: Int,
        secondCorrect: Boolean
    )
    suspend fun submitSection6CustomResult(
        dayId: Int,
        questionId: Int,
        firstTeamId: Int,
        firstPoints: Int,
        firstAllCorrectBonus: Boolean,
        secondTeamId: Int,
        secondPoints: Int,
        secondAllCorrectBonus: Boolean
    )
    suspend fun submitSection7Result(
        dayId: Int,
        questionId: Int,
        teamId: Int,
        isCorrect: Boolean,
        pointsAwarded: Int,
        reason: String
    ): Long
    suspend fun submitSection8QuranResult(
        dayId: Int,
        questionId: Int,
        teamId: Int,
        isCorrect: Boolean,
        pointsAwarded: Int,
        reason: String
    ): Long
    suspend fun submitSection8Transfer(
        dayId: Int,
        fromTeamId: Int,
        toTeamId: Int,
        points: Int,
        reason: String
    ): Long
    suspend fun submitSection9Result(
        dayId: Int,
        questionId: Int,
        teamId: Int,
        isCorrect: Boolean,
        pointsAwarded: Int,
        reason: String
    ): Long
    suspend fun undoLastAnswer(dayId: Int): Int
    suspend fun recordOrderSubmission(submission: OrderSubmission): Long
    fun observeOrderSubmissions(dayId: Int, sectionId: Int): Flow<List<OrderSubmission>>
}
