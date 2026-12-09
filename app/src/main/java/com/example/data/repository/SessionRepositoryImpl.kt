package com.example.data.repository

import androidx.room.withTransaction
import com.example.data.local.dao.OrderSubmissionDao
import com.example.data.local.dao.QuestionDao
import com.example.data.local.dao.ScoreTransactionDao
import com.example.data.local.dao.SessionAnswerDao
import com.example.data.local.dao.TransferDao
import com.example.data.local.db.AppDatabase
import com.example.data.local.entity.OrderSubmissionEntity
import com.example.data.local.entity.SessionAnswerEntity
import com.example.data.mapper.SessionAnswerMapper
import com.example.data.mapper.toDomain
import com.example.data.mapper.toEntity
import com.example.domain.model.OrderSubmission
import com.example.domain.model.ScoreEvent
import com.example.domain.model.ScoreResult
import com.example.domain.model.SessionAnswer
import com.example.domain.repository.SessionRepository
import com.example.domain.scoring.ScoreEngine
import com.example.domain.scoring.ScoringRules
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class SessionRepositoryImpl(
    private val db: AppDatabase,
    private val sessionAnswerDao: SessionAnswerDao,
    private val orderSubmissionDao: OrderSubmissionDao,
    private val scoreTransactionDao: ScoreTransactionDao,
    private val scoreEngine: ScoreEngine,
    private val mapper: SessionAnswerMapper = SessionAnswerMapper(),
    private val questionDao: QuestionDao = db.questionDao(),
    private val transferDao: TransferDao = db.transferDao()
) : SessionRepository {

    override fun observeAnswersByDay(dayId: Int): Flow<List<SessionAnswer>> =
        sessionAnswerDao.observeByDay(dayId).map { list -> list.map(mapper::toDomain) }

    override fun observeAnswersByDayAndSection(dayId: Int, sectionId: Int): Flow<List<SessionAnswer>> =
        sessionAnswerDao.observeByDayAndSection(dayId, sectionId).map { list -> list.map(mapper::toDomain) }

    override suspend fun getLastAnswer(dayId: Int): SessionAnswer? =
        sessionAnswerDao.getLastForDay(dayId)?.let(mapper::toDomain)

    override suspend fun getAnsweredContestantsInSection2(dayId: Int): Set<Int> =
        sessionAnswerDao.getAnsweredContestantsInSection2(dayId).toSet()

    override suspend fun recordAnswer(answer: SessionAnswer): Long =
        sessionAnswerDao.insert(mapper.toEntity(answer))

    override suspend fun submitAnswerWithScore(
        dayId: Int,
        sectionId: Int,
        questionId: Int,
        contestantId: Int?,
        teamId: Int?,
        isCorrect: Boolean,
        points: Int,
        penalty: Int,
        reason: String
    ): Long = db.withTransaction {
        val awarded = if (isCorrect) points else penalty
        val answerId = sessionAnswerDao.insert(
            SessionAnswerEntity(
                dayId = dayId,
                sectionId = sectionId,
                questionId = questionId,
                teamId = teamId,
                contestantId = contestantId,
                isCorrect = isCorrect,
                pointsAwarded = awarded
            )
        )

        if (isCorrect && points > 0) {
            val event = ScoreEvent.CorrectAnswer(
                dayId = dayId,
                sectionId = sectionId,
                questionId = questionId,
                contestantId = contestantId,
                teamId = teamId,
                points = points,
                reason = reason,
                relatedAnswerId = answerId
            )
            when (val result = scoreEngine.apply(event)) {
                is ScoreResult.Failure -> error(result.message)
                is ScoreResult.Success -> Unit
            }
        } else if (!isCorrect && penalty < 0) {
            val event = ScoreEvent.WrongAnswer(
                dayId = dayId,
                sectionId = sectionId,
                questionId = questionId,
                contestantId = contestantId,
                teamId = teamId,
                penalty = penalty,
                reason = reason,
                relatedAnswerId = answerId
            )
            when (val result = scoreEngine.apply(event)) {
                is ScoreResult.Failure -> error(result.message)
                is ScoreResult.Success -> Unit
            }
        }
        answerId
    }

    override suspend fun submitSection3Answer(
        dayId: Int,
        questionId: Int,
        answeringTeamId: Int,
        otherTeamId: Int,
        isCorrect: Boolean
    ): Long = db.withTransaction {
        require(answeringTeamId != otherTeamId) { "يجب اختيار فريقين مختلفين" }

        val answerId = sessionAnswerDao.insert(
            SessionAnswerEntity(
                dayId = dayId,
                sectionId = 3,
                questionId = questionId,
                teamId = answeringTeamId,
                contestantId = null,
                isCorrect = isCorrect,
                pointsAwarded = if (isCorrect) {
                    ScoringRules.S3_CORRECT_POINTS
                } else {
                    -ScoringRules.S3_WRONG_TRANSFER_POINTS
                }
            )
        )

        val event = if (isCorrect) {
            ScoreEvent.CorrectAnswer(
                dayId = dayId,
                sectionId = 3,
                questionId = questionId,
                contestantId = null,
                teamId = answeringTeamId,
                points = ScoringRules.S3_CORRECT_POINTS,
                reason = "تخمين صحيح",
                relatedAnswerId = answerId
            )
        } else {
            ScoreEvent.Transfer(
                dayId = dayId,
                sectionId = 3,
                fromTeamId = answeringTeamId,
                toTeamId = otherTeamId,
                points = ScoringRules.S3_WRONG_TRANSFER_POINTS,
                reason = "تخمين خاطئ — نقل نقاط",
                relatedAnswerId = answerId
            )
        }

        when (val result = scoreEngine.apply(event)) {
            is ScoreResult.Failure -> error(result.message)
            is ScoreResult.Success -> answerId
        }
    }

    override suspend fun submitSection4Answer(
        dayId: Int,
        questionId: Int,
        teamId: Int,
        isCorrect: Boolean
    ): Long = db.withTransaction {
        val question = questionDao.getById(questionId)
            ?: error("السؤال غير موجود")
        val correctPoints = question.points.coerceAtLeast(1)
        val awarded = if (isCorrect) correctPoints else ScoringRules.S4_DEFAULT_WRONG_PENALTY

        val answerId = sessionAnswerDao.insert(
            SessionAnswerEntity(
                dayId = dayId,
                sectionId = 4,
                questionId = questionId,
                teamId = teamId,
                contestantId = null,
                isCorrect = isCorrect,
                pointsAwarded = awarded
            )
        )

        val event = if (isCorrect) {
            ScoreEvent.CorrectAnswer(
                dayId = dayId,
                sectionId = 4,
                questionId = questionId,
                contestantId = null,
                teamId = teamId,
                points = correctPoints,
                reason = "إجابة صحيحة - فقرة 4",
                relatedAnswerId = answerId
            )
        } else {
            ScoreEvent.WrongAnswer(
                dayId = dayId,
                sectionId = 4,
                questionId = questionId,
                contestantId = null,
                teamId = teamId,
                penalty = ScoringRules.S4_DEFAULT_WRONG_PENALTY,
                reason = "إجابة خاطئة - فقرة 4",
                relatedAnswerId = answerId
            )
        }

        when (val result = scoreEngine.apply(event)) {
            is ScoreResult.Failure -> error(result.message)
            is ScoreResult.Success -> answerId
        }
    }

    override suspend fun submitSection4Round(
        dayId: Int,
        questionId: Int,
        teamId: Int,
        isCorrect: Boolean,
        correctPoints: Int,
        wrongPenalty: Int
    ): Long = db.withTransaction {
        val pts = correctPoints.coerceAtLeast(1)
        val pen = if (wrongPenalty <= 0) wrongPenalty else -kotlin.math.abs(wrongPenalty)
        val awarded = if (isCorrect) pts else pen

        val answerId = sessionAnswerDao.insert(
            SessionAnswerEntity(
                dayId = dayId,
                sectionId = 4,
                questionId = questionId,
                teamId = teamId,
                contestantId = null,
                isCorrect = isCorrect,
                pointsAwarded = awarded
            )
        )

        if (isCorrect && pts > 0) {
            val event = ScoreEvent.CorrectAnswer(
                dayId = dayId,
                sectionId = 4,
                questionId = questionId,
                contestantId = null,
                teamId = teamId,
                points = pts,
                reason = "إجابة صحيحة - جماعية المحاور (ف4)",
                relatedAnswerId = answerId
            )
            when (val result = scoreEngine.apply(event)) {
                is ScoreResult.Failure -> error(result.message)
                is ScoreResult.Success -> Unit
            }
        } else if (!isCorrect && pen < 0) {
            val event = ScoreEvent.WrongAnswer(
                dayId = dayId,
                sectionId = 4,
                questionId = questionId,
                contestantId = null,
                teamId = teamId,
                penalty = pen,
                reason = "إجابة خاطئة وتبادل الدور - فقرة 4",
                relatedAnswerId = answerId
            )
            when (val result = scoreEngine.apply(event)) {
                is ScoreResult.Failure -> error(result.message)
                is ScoreResult.Success -> Unit
            }
        }
        if (isCorrect && questionId > 0) {
            questionDao.markUsed(questionId, true)
        }
        answerId
    }

    override suspend fun submitSection5Batch(
        dayId: Int,
        teamId: Int,
        answers: Map<Int, Boolean>,
        contestantId: Int?
    ): Int = db.withTransaction {
        val existingForTeam = sessionAnswerDao.getByDayAndSection(dayId, 5)
            .filter { it.teamId == teamId }
            .map { it.questionId }
            .toSet()

        var correct = 0
        answers.forEach { (qId, isCorrect) ->
            if (qId in existingForTeam) return@forEach
            val awarded = if (isCorrect) ScoringRules.S5_CORRECT else 0
            val answerId = sessionAnswerDao.insert(
                SessionAnswerEntity(
                    dayId = dayId,
                    sectionId = 5,
                    questionId = qId,
                    teamId = teamId,
                    contestantId = contestantId,
                    isCorrect = isCorrect,
                    pointsAwarded = awarded
                )
            )
            if (isCorrect) {
                when (
                    val result = scoreEngine.apply(
                        ScoreEvent.TeamBonus(
                            dayId = dayId,
                            sectionId = 5,
                            teamId = teamId,
                            points = ScoringRules.S5_CORRECT,
                            reason = "صح/خطأ — إجابة صحيحة (#$qId)",
                            relatedAnswerId = answerId
                        )
                    )
                ) {
                    is ScoreResult.Failure -> error(result.message)
                    is ScoreResult.Success -> Unit
                }
                correct++
            }
        }
        correct
    }

    override suspend fun submitSection6Result(
        dayId: Int,
        questionId: Int,
        firstTeamId: Int,
        firstCorrect: Boolean,
        secondTeamId: Int,
        secondCorrect: Boolean
    ) {
        require(firstTeamId != secondTeamId) { "يجب اختيار فريقين مختلفين" }

        db.withTransaction {
            val firstBonus = if (firstCorrect) ScoringRules.S6_FIRST_CORRECT_BONUS else 0
            val firstBase = if (firstCorrect) ScoringRules.S6_FIRST_CORRECT_TEAM else 0
            val firstTotal = firstBase + firstBonus
            val secondTotal = if (secondCorrect) ScoringRules.S6_SECOND_CORRECT_TEAM else 0

            orderSubmissionDao.insert(
                OrderSubmissionEntity(
                    dayId = dayId,
                    sectionId = 6,
                    teamId = firstTeamId,
                    submittedOrder = listOf("الأول"),
                    isCorrect = firstCorrect,
                    rank = 1,
                    pointsAwarded = firstTotal
                )
            )
            orderSubmissionDao.insert(
                OrderSubmissionEntity(
                    dayId = dayId,
                    sectionId = 6,
                    teamId = secondTeamId,
                    submittedOrder = listOf("الثاني"),
                    isCorrect = secondCorrect,
                    rank = 2,
                    pointsAwarded = secondTotal
                )
            )

            val answerFirstId = sessionAnswerDao.insert(
                SessionAnswerEntity(
                    dayId = dayId,
                    sectionId = 6,
                    questionId = questionId,
                    teamId = firstTeamId,
                    contestantId = null,
                    isCorrect = firstCorrect,
                    pointsAwarded = firstTotal
                )
            )
            val answerSecondId = sessionAnswerDao.insert(
                SessionAnswerEntity(
                    dayId = dayId,
                    sectionId = 6,
                    questionId = questionId,
                    teamId = secondTeamId,
                    contestantId = null,
                    isCorrect = secondCorrect,
                    pointsAwarded = secondTotal
                )
            )

            if (firstTotal > 0) {
                when (
                    val result = scoreEngine.apply(
                        ScoreEvent.TeamBonus(
                            dayId = dayId,
                            sectionId = 6,
                            teamId = firstTeamId,
                            points = firstTotal,
                            reason = "ترتيب — أول صحيح (+$firstBonus مكافأة)",
                            relatedAnswerId = answerFirstId
                        )
                    )
                ) {
                    is ScoreResult.Failure -> error(result.message)
                    is ScoreResult.Success -> Unit
                }
            }
            if (secondTotal > 0) {
                when (
                    val result = scoreEngine.apply(
                        ScoreEvent.TeamBonus(
                            dayId = dayId,
                            sectionId = 6,
                            teamId = secondTeamId,
                            points = secondTotal,
                            reason = "ترتيب — ثاني صحيح",
                            relatedAnswerId = answerSecondId
                        )
                    )
                ) {
                    is ScoreResult.Failure -> error(result.message)
                    is ScoreResult.Success -> Unit
                }
            }
        }
    }

    override suspend fun submitSection6CustomResult(
        dayId: Int,
        questionId: Int,
        firstTeamId: Int,
        firstPoints: Int,
        firstAllCorrectBonus: Boolean,
        secondTeamId: Int,
        secondPoints: Int,
        secondAllCorrectBonus: Boolean
    ) {
        require(firstTeamId != secondTeamId) { "يجب اختيار فريقين مختلفين" }

        db.withTransaction {
            val firstSafePts = firstPoints.coerceIn(0, 10)
            val secondSafePts = secondPoints.coerceIn(0, 10)
            val firstBonus = if (firstAllCorrectBonus) ScoringRules.S6_FIRST_CORRECT_BONUS else 0
            val secondBonus = if (secondAllCorrectBonus) ScoringRules.S6_FIRST_CORRECT_BONUS else 0
            val firstTotal = firstSafePts + firstBonus
            val secondTotal = secondSafePts + secondBonus

            orderSubmissionDao.insert(
                OrderSubmissionEntity(
                    dayId = dayId,
                    sectionId = 6,
                    teamId = firstTeamId,
                    submittedOrder = listOf("الورقة الأولى"),
                    isCorrect = firstTotal > 0,
                    rank = 1,
                    pointsAwarded = firstTotal
                )
            )
            orderSubmissionDao.insert(
                OrderSubmissionEntity(
                    dayId = dayId,
                    sectionId = 6,
                    teamId = secondTeamId,
                    submittedOrder = listOf("الورقة الثانية"),
                    isCorrect = secondTotal > 0,
                    rank = 2,
                    pointsAwarded = secondTotal
                )
            )

            val answerFirstId = sessionAnswerDao.insert(
                SessionAnswerEntity(
                    dayId = dayId,
                    sectionId = 6,
                    questionId = questionId,
                    teamId = firstTeamId,
                    contestantId = null,
                    isCorrect = firstTotal > 0,
                    pointsAwarded = firstTotal
                )
            )
            val answerSecondId = sessionAnswerDao.insert(
                SessionAnswerEntity(
                    dayId = dayId,
                    sectionId = 6,
                    questionId = questionId,
                    teamId = secondTeamId,
                    contestantId = null,
                    isCorrect = secondTotal > 0,
                    pointsAwarded = secondTotal
                )
            )

            if (firstTotal > 0) {
                val reason = if (firstBonus > 0) {
                    "ترتيب — الورقة الأولى ($firstSafePts + $firstBonus أسبقية)"
                } else {
                    "ترتيب — الورقة الأولى ($firstSafePts نقاط)"
                }
                when (
                    val result = scoreEngine.apply(
                        ScoreEvent.TeamBonus(
                            dayId = dayId,
                            sectionId = 6,
                            teamId = firstTeamId,
                            points = firstTotal,
                            reason = reason,
                            relatedAnswerId = answerFirstId
                        )
                    )
                ) {
                    is ScoreResult.Failure -> error(result.message)
                    is ScoreResult.Success -> Unit
                }
            }
            if (secondTotal > 0) {
                val reason = if (secondBonus > 0) {
                    "ترتيب — الورقة الثانية ($secondSafePts + $secondBonus)"
                } else {
                    "ترتيب — الورقة الثانية ($secondSafePts نقاط)"
                }
                when (
                    val result = scoreEngine.apply(
                        ScoreEvent.TeamBonus(
                            dayId = dayId,
                            sectionId = 6,
                            teamId = secondTeamId,
                            points = secondTotal,
                            reason = reason,
                            relatedAnswerId = answerSecondId
                        )
                    )
                ) {
                    is ScoreResult.Failure -> error(result.message)
                    is ScoreResult.Success -> Unit
                }
            }
            if (questionId > 0) {
                questionDao.markUsed(questionId, true)
            }
        }
    }

    override suspend fun submitSection7Result(
        dayId: Int,
        questionId: Int,
        teamId: Int,
        isCorrect: Boolean,
        pointsAwarded: Int,
        reason: String
    ): Long = submitFlexibleSectionResult(
        dayId = dayId,
        sectionId = 7,
        questionId = questionId,
        teamId = teamId,
        isCorrect = isCorrect,
        pointsAwarded = pointsAwarded,
        reason = reason
    )

    override suspend fun submitSection8QuranResult(
        dayId: Int,
        questionId: Int,
        teamId: Int,
        isCorrect: Boolean,
        pointsAwarded: Int,
        reason: String
    ): Long = submitFlexibleSectionResult(
        dayId = dayId,
        sectionId = 8,
        questionId = questionId,
        teamId = teamId,
        isCorrect = isCorrect,
        pointsAwarded = pointsAwarded,
        reason = reason
    )

    override suspend fun submitSection8Transfer(
        dayId: Int,
        fromTeamId: Int,
        toTeamId: Int,
        points: Int,
        reason: String
    ): Long = db.withTransaction {
        require(fromTeamId != toTeamId) { "يجب اختيار فريقين مختلفين للتحويل" }
        require(points >= ScoringRules.S8_MIN_TRANSFER) { "الحد الأدنى للتحويل نقطة واحدة" }

        val answerId = sessionAnswerDao.insert(
            SessionAnswerEntity(
                dayId = dayId,
                sectionId = 8,
                questionId = 0,
                teamId = toTeamId,
                contestantId = null,
                isCorrect = true,
                pointsAwarded = points
            )
        )

        when (
            val result = scoreEngine.apply(
                ScoreEvent.Transfer(
                    dayId = dayId,
                    sectionId = 8,
                    fromTeamId = fromTeamId,
                    toTeamId = toTeamId,
                    points = points,
                    reason = reason.ifBlank { "تحويل نقاط في الفقرة 8" },
                    relatedAnswerId = answerId
                )
            )
        ) {
            is ScoreResult.Failure -> error(result.message)
            is ScoreResult.Success -> answerId
        }
    }

    override suspend fun submitSection9Result(
        dayId: Int,
        questionId: Int,
        teamId: Int,
        isCorrect: Boolean,
        pointsAwarded: Int,
        reason: String
    ): Long = submitFlexibleSectionResult(
        dayId = dayId,
        sectionId = 9,
        questionId = questionId,
        teamId = teamId,
        isCorrect = isCorrect,
        pointsAwarded = pointsAwarded,
        reason = reason
    )

    private suspend fun submitFlexibleSectionResult(
        dayId: Int,
        sectionId: Int,
        questionId: Int,
        teamId: Int,
        isCorrect: Boolean,
        pointsAwarded: Int,
        reason: String
    ): Long = db.withTransaction {
        val answerId = sessionAnswerDao.insert(
            SessionAnswerEntity(
                dayId = dayId,
                sectionId = sectionId,
                questionId = questionId,
                teamId = teamId,
                contestantId = null,
                isCorrect = isCorrect,
                pointsAwarded = pointsAwarded
            )
        )

        if (pointsAwarded > 0) {
            when (
                val result = scoreEngine.apply(
                    ScoreEvent.TeamBonus(
                        dayId = dayId,
                        sectionId = sectionId,
                        teamId = teamId,
                        points = pointsAwarded,
                        reason = reason,
                        relatedAnswerId = answerId
                    )
                )
            ) {
                is ScoreResult.Failure -> error(result.message)
                is ScoreResult.Success -> Unit
            }
        } else if (pointsAwarded < 0) {
            when (
                val result = scoreEngine.apply(
                    ScoreEvent.WrongAnswer(
                        dayId = dayId,
                        sectionId = sectionId,
                        questionId = questionId,
                        contestantId = null,
                        teamId = teamId,
                        penalty = pointsAwarded,
                        reason = reason,
                        relatedAnswerId = answerId
                    )
                )
            ) {
                is ScoreResult.Failure -> error(result.message)
                is ScoreResult.Success -> Unit
            }
        }
        if (questionId > 0) {
            questionDao.markUsed(questionId, true)
        }
        answerId
    }

    override suspend fun undoLastAnswer(dayId: Int): Int = db.withTransaction {
        val last = sessionAnswerDao.getLastForDay(dayId)
            ?: error("لا توجد إجابات للتراجع عنها")

        val answersToUndo = if (last.sectionId == 6) {
            sessionAnswerDao.getByDayAndSection(dayId, 6)
                .filter { it.questionId == last.questionId }
                .ifEmpty { listOf(last) }
        } else {
            listOf(last)
        }

        answersToUndo.forEach { target ->
            val relatedTransactions = scoreTransactionDao.getByRelatedAnswerId(target.id)
            relatedTransactions.forEach { tx ->
                when (val res = scoreEngine.reverse(tx.id, "تراجع عن إجابة")) {
                    is ScoreResult.Failure -> error(res.message)
                    is ScoreResult.Success -> Unit
                }
            }

            transferDao.deleteByRelatedAnswerId(target.id)
            if (target.sectionId == 6 && target.teamId != null) {
                orderSubmissionDao.deleteByDaySectionAndTeam(dayId, 6, target.teamId)
            }

            sessionAnswerDao.deleteById(target.id)
            if (target.questionId > 0 && sessionAnswerDao.countByQuestionId(target.questionId) == 0) {
                questionDao.markUsed(target.questionId, false)
            }
        }
        last.sectionId
    }

    override suspend fun recordOrderSubmission(submission: OrderSubmission): Long =
        orderSubmissionDao.insert(submission.toEntity())

    override fun observeOrderSubmissions(dayId: Int, sectionId: Int): Flow<List<OrderSubmission>> =
        orderSubmissionDao.observeByDayAndSection(dayId, sectionId).map { list -> list.map { it.toDomain() } }
}
