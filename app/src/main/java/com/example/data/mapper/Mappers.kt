package com.example.data.mapper

import com.example.data.local.entity.AxisEntity
import com.example.data.local.entity.ContestantEntity
import com.example.data.local.entity.DayEntity
import com.example.data.local.entity.OrderSubmissionEntity
import com.example.data.local.entity.QuestionEntity
import com.example.data.local.entity.ScoreTransactionEntity
import com.example.data.local.entity.SectionEntity
import com.example.data.local.entity.SessionAnswerEntity
import com.example.data.local.entity.TeamEntity
import com.example.data.local.entity.TransferEntity
import com.example.domain.model.Axis
import com.example.domain.model.Contestant
import com.example.domain.model.Day
import com.example.domain.model.DayStatus
import com.example.domain.model.OrderSubmission
import com.example.domain.model.Question
import com.example.domain.model.ScoreTransaction
import com.example.domain.model.Section
import com.example.domain.model.SectionParticipationMode
import com.example.domain.model.SectionType
import com.example.domain.model.SessionAnswer
import com.example.domain.model.Team
import com.example.domain.model.Transfer

fun TeamEntity.toDomain(): Team = Team(id = id, name = name, color = color, totalPoints = totalPoints)
fun Team.toEntity(): TeamEntity = TeamEntity(id = id, name = name, color = color, totalPoints = totalPoints)

fun ContestantEntity.toDomain(): Contestant = Contestant(
    id = id,
    name = name,
    teamId = teamId,
    displayNumber = displayNumber,
    isLeader = isLeader,
    totalPoints = totalPoints,
    isActive = isActive
)

fun Contestant.toEntity(): ContestantEntity = ContestantEntity(
    id = id,
    name = name,
    teamId = teamId,
    displayNumber = displayNumber,
    isLeader = isLeader,
    totalPoints = totalPoints,
    isActive = isActive
)

fun DayEntity.toDomain(): Day = Day(
    id = id,
    title = title,
    status = DayStatus.fromDb(status),
    currentSection = currentSection,
    sessionAxisId = sessionAxisId,
    startedAt = startedAt,
    finishedAt = finishedAt
)

fun SectionEntity.toDomain(): Section = Section(
    id = id,
    name = name,
    description = description,
    type = SectionType.fromDb(type),
    sortOrder = sortOrder,
    isEnabled = isEnabled,
    participationMode = SectionParticipationMode.fromDb(participationMode),
    correctPoints = correctPoints,
    wrongPenalty = wrongPenalty,
    guideText = guideText,
    requirementsText = requirementsText
)

fun Section.toEntity(): SectionEntity = SectionEntity(
    id = id,
    name = name,
    description = description,
    type = type.name,
    sortOrder = sortOrder,
    isEnabled = isEnabled,
    participationMode = participationMode.name,
    correctPoints = correctPoints,
    wrongPenalty = wrongPenalty,
    guideText = guideText,
    requirementsText = requirementsText
)

fun AxisEntity.toDomain(): Axis = Axis(id = id, name = name, sectionId = sectionId)

fun QuestionEntity.toDomain(): Question = Question(
    id = id,
    sectionId = sectionId,
    axisId = axisId,
    text = text,
    answer = answer,
    options = options,
    difficulty = difficulty,
    points = points,
    isUsed = isUsed
)

fun Question.toEntity(): QuestionEntity = QuestionEntity(
    id = id,
    sectionId = sectionId,
    axisId = axisId,
    text = text,
    answer = answer,
    options = options,
    difficulty = difficulty,
    points = points,
    isUsed = isUsed
)

fun SessionAnswerEntity.toDomain(): SessionAnswer = SessionAnswer(
    id = id,
    dayId = dayId,
    sectionId = sectionId,
    questionId = questionId,
    teamId = teamId,
    contestantId = contestantId,
    isCorrect = isCorrect,
    pointsAwarded = pointsAwarded,
    createdAt = createdAt
)

fun SessionAnswer.toEntity(): SessionAnswerEntity = SessionAnswerEntity(
    id = id,
    dayId = dayId,
    sectionId = sectionId,
    questionId = questionId,
    teamId = teamId,
    contestantId = contestantId,
    isCorrect = isCorrect,
    pointsAwarded = pointsAwarded,
    createdAt = createdAt
)

fun ScoreTransactionEntity.toDomain(): ScoreTransaction = ScoreTransaction(
    id = id,
    dayId = dayId,
    sectionId = sectionId,
    teamId = teamId,
    contestantId = contestantId,
    delta = delta,
    reason = reason,
    relatedAnswerId = relatedAnswerId,
    isReversed = isReversed,
    createdAt = createdAt
)

fun ScoreTransaction.toEntity(): ScoreTransactionEntity = ScoreTransactionEntity(
    id = id,
    dayId = dayId,
    sectionId = sectionId,
    teamId = teamId,
    contestantId = contestantId,
    delta = delta,
    reason = reason,
    relatedAnswerId = relatedAnswerId,
    isReversed = isReversed,
    createdAt = createdAt
)

fun TransferEntity.toDomain(): Transfer = Transfer(
    id = id,
    dayId = dayId,
    sectionId = sectionId,
    fromTeamId = fromTeamId,
    toTeamId = toTeamId,
    points = points,
    reason = reason,
    relatedAnswerId = relatedAnswerId,
    createdAt = createdAt
)

fun Transfer.toEntity(): TransferEntity = TransferEntity(
    id = id,
    dayId = dayId,
    sectionId = sectionId,
    fromTeamId = fromTeamId,
    toTeamId = toTeamId,
    points = points,
    reason = reason,
    relatedAnswerId = relatedAnswerId,
    createdAt = createdAt
)

fun OrderSubmissionEntity.toDomain(): OrderSubmission = OrderSubmission(
    id = id,
    dayId = dayId,
    sectionId = sectionId,
    teamId = teamId,
    submittedOrder = submittedOrder,
    isCorrect = isCorrect,
    rank = rank,
    pointsAwarded = pointsAwarded,
    createdAt = createdAt
)

fun OrderSubmission.toEntity(): OrderSubmissionEntity = OrderSubmissionEntity(
    id = id,
    dayId = dayId,
    sectionId = sectionId,
    teamId = teamId,
    submittedOrder = submittedOrder,
    isCorrect = isCorrect,
    rank = rank,
    pointsAwarded = pointsAwarded,
    createdAt = createdAt
)
