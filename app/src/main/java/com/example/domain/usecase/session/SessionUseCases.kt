package com.example.domain.usecase.session

import com.example.domain.model.Day
import com.example.domain.model.DayStatus
import com.example.domain.model.ScoreEvent
import com.example.domain.model.ScoreResult
import com.example.domain.model.Section
import com.example.domain.model.SessionAnswer
import com.example.domain.repository.DayRepository
import com.example.domain.repository.ScoreRepository
import com.example.domain.repository.SessionRepository
import com.example.domain.scoring.ScoreEngine
import com.example.domain.scoring.ScoringRules
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first

class GetDaysUseCase(
    private val dayRepository: DayRepository
) {
    operator fun invoke(): Flow<List<Day>> = dayRepository.observeDays()
}

class GetDayUseCase(
    private val dayRepository: DayRepository
) {
    operator fun invoke(dayId: Int): Flow<Day?> = dayRepository.observeDay(dayId)
}

class GetSectionsUseCase(
    private val dayRepository: DayRepository
) {
    operator fun invoke(): Flow<List<Section>> = dayRepository.observeSections()
}

class StartDayUseCase(
    private val dayRepository: DayRepository
) {
    suspend operator fun invoke(dayId: Int): Result<Unit> = runCatching {
        val day = dayRepository.getDay(dayId) ?: error("اليوم غير موجود")
        if (day.status == DayStatus.PENDING) {
            val firstSectionId = dayRepository.observeSections().first()
                .filter { it.isEnabled }
                .sortedBy { it.sortOrder }
                .firstOrNull()?.id ?: 1
            dayRepository.updateDayStatus(dayId, DayStatus.IN_PROGRESS)
            dayRepository.updateCurrentSection(dayId, firstSectionId)
        }
    }
}

class FinishDayUseCase(
    private val dayRepository: DayRepository
) {
    suspend operator fun invoke(dayId: Int): Result<Unit> = runCatching {
        dayRepository.updateDayStatus(dayId, DayStatus.COMPLETED)
    }
}

class UpdateCurrentSectionUseCase(
    private val dayRepository: DayRepository
) {
    suspend operator fun invoke(dayId: Int, section: Int): Result<Unit> = runCatching {
        require(section in 1..9) { "رقم الفقرة يجب أن يكون بين 1 و 9" }
        dayRepository.updateCurrentSection(dayId, section)
    }
}

class UpdateSessionAxisUseCase(
    private val dayRepository: DayRepository
) {
    suspend operator fun invoke(dayId: Int, axisId: Int?): Result<Unit> = runCatching {
        dayRepository.updateSessionAxis(dayId, axisId)
    }
}

class SubmitAnswerUseCase(
    private val scoreEngine: ScoreEngine
) {
    suspend operator fun invoke(event: ScoreEvent): ScoreResult = scoreEngine.apply(event)
}

class SubmitSessionAnswerUseCase(
    private val sessionRepository: SessionRepository
) {
    suspend operator fun invoke(
        dayId: Int,
        sectionId: Int,
        questionId: Int,
        contestantId: Int?,
        teamId: Int?,
        isCorrect: Boolean,
        pointsOverride: Int? = null,
        penaltyOverride: Int? = null,
        customReason: String? = null
    ): Result<Long> = runCatching {
        val (defaultCorrect, defaultWrong) = when (sectionId) {
            1 -> ScoringRules.S1_CORRECT_CONTESTANT to ScoringRules.S1_WRONG_CONTESTANT
            2 -> ScoringRules.S2_CORRECT_CONTESTANT to ScoringRules.S2_WRONG_CONTESTANT
            else -> 1 to -1
        }
        val correctPts = (pointsOverride ?: defaultCorrect).coerceAtLeast(0)
        val wrongPts = penaltyOverride ?: defaultWrong
        val reason = customReason?.takeIf { it.isNotBlank() }
            ?: if (isCorrect) "إجابة صحيحة - فقرة $sectionId" else "إجابة خاطئة - فقرة $sectionId"
        sessionRepository.submitAnswerWithScore(
            dayId = dayId,
            sectionId = sectionId,
            questionId = questionId,
            contestantId = contestantId,
            teamId = teamId,
            isCorrect = isCorrect,
            points = correctPts,
            penalty = wrongPts,
            reason = reason
        )
    }
}

class UndoLastAnswerUseCase(
    private val sessionRepository: SessionRepository
) {
    suspend operator fun invoke(dayId: Int): Result<Int> = runCatching {
        sessionRepository.undoLastAnswer(dayId)
    }
}

class UndoLastActionUseCase(
    private val scoreRepository: ScoreRepository,
    private val scoreEngine: ScoreEngine
) {
    suspend operator fun invoke(dayId: Int): ScoreResult {
        val latest = scoreRepository.getLatestActiveTransaction(dayId)
            ?: return ScoreResult.Failure("لا توجد حركات للتراجع عنها")
        return scoreEngine.reverse(latest.id, "تراجع عن آخر حركة")
    }
}

class GetAnswersForDayUseCase(
    private val sessionRepository: SessionRepository
) {
    operator fun invoke(dayId: Int): Flow<List<SessionAnswer>> =
        sessionRepository.observeAnswersByDay(dayId)
}

/**
 * الفقرة 3 — تخمين:
 *  - صحيح → +3 للفريق المجيب فقط
 *  - خاطئ → نقل 3 نقاط من الفريق المجيب إلى الفريق الآخر
 */
class SubmitSection3AnswerUseCase(
    private val sessionRepository: SessionRepository
) {
    suspend operator fun invoke(
        dayId: Int,
        questionId: Int,
        answeringTeamId: Int,
        otherTeamId: Int,
        isCorrect: Boolean
    ): Result<Long> = runCatching {
        sessionRepository.submitSection3Answer(
            dayId = dayId,
            questionId = questionId,
            answeringTeamId = answeringTeamId,
            otherTeamId = otherTeamId,
            isCorrect = isCorrect
        )
    }
}

/**
 * الفقرة 4 — حرة/جماعية إضافية:
 *  - الصحيح = نقاط السؤال نفسه
 *  - الخطأ = S4_DEFAULT_WRONG_PENALTY
 */
class SubmitSection4AnswerUseCase(
    private val sessionRepository: SessionRepository
) {
    suspend operator fun invoke(
        dayId: Int,
        questionId: Int,
        teamId: Int,
        isCorrect: Boolean
    ): Result<Long> = runCatching {
        sessionRepository.submitSection4Answer(
            dayId = dayId,
            questionId = questionId,
            teamId = teamId,
            isCorrect = isCorrect
        )
    }
}

class SubmitSection4RoundUseCase(
    private val sessionRepository: SessionRepository
) {
    suspend operator fun invoke(
        dayId: Int,
        questionId: Int,
        teamId: Int,
        isCorrect: Boolean,
        correctPoints: Int = ScoringRules.S4_ROUND_CORRECT,
        wrongPenalty: Int = ScoringRules.S4_ROUND_WRONG
    ): Result<Long> = runCatching {
        sessionRepository.submitSection4Round(
            dayId = dayId,
            questionId = questionId,
            teamId = teamId,
            isCorrect = isCorrect,
            correctPoints = correctPoints,
            wrongPenalty = wrongPenalty
        )
    }
}

/**
 * الفقرة 5 — صح/خطأ:
 * دفعة واحدة لكل فريق (+1 لكل إجابة صحيحة بدون خصم).
 */
class SubmitSection5BatchUseCase(
    private val sessionRepository: SessionRepository
) {
    suspend operator fun invoke(
        dayId: Int,
        teamId: Int,
        answers: Map<Int, Boolean>,
        contestantId: Int? = null
    ): Result<Int> = runCatching {
        sessionRepository.submitSection5Batch(
            dayId = dayId,
            teamId = teamId,
            answers = answers,
            contestantId = contestantId
        )
    }
}

/**
 * الفقرة 6 — ترتيب:
 *  - أول صحيح: +6 (+5 + 1 مكافأة)
 *  - ثاني صحيح: +5
 *  - خطأ: 0
 */
class SubmitSection6ResultUseCase(
    private val sessionRepository: SessionRepository
) {
    suspend operator fun invoke(
        dayId: Int,
        questionId: Int,
        firstTeamId: Int,
        firstCorrect: Boolean,
        secondTeamId: Int,
        secondCorrect: Boolean
    ): Result<Unit> = runCatching {
        sessionRepository.submitSection6Result(
            dayId = dayId,
            questionId = questionId,
            firstTeamId = firstTeamId,
            firstCorrect = firstCorrect,
            secondTeamId = secondTeamId,
            secondCorrect = secondCorrect
        )
    }
}

/**
 * الفقرة 6 المرنة حسب الخطة:
 * نقاط حسب عدد الإجابات الصحيحة (0..5) + مكافأة أسبقية (+1) لأول ورقة إن أجابت الكل صح.
 */
class SubmitSection6CustomResultUseCase(
    private val sessionRepository: SessionRepository
) {
    suspend operator fun invoke(
        dayId: Int,
        questionId: Int,
        firstTeamId: Int,
        firstPoints: Int,
        firstAllCorrectBonus: Boolean,
        secondTeamId: Int,
        secondPoints: Int,
        secondAllCorrectBonus: Boolean
    ): Result<Unit> = runCatching {
        sessionRepository.submitSection6CustomResult(
            dayId = dayId,
            questionId = questionId,
            firstTeamId = firstTeamId,
            firstPoints = firstPoints,
            firstAllCorrectBonus = firstAllCorrectBonus,
            secondTeamId = secondTeamId,
            secondPoints = secondPoints,
            secondAllCorrectBonus = secondAllCorrectBonus
        )
    }
}

class UpdateSectionUseCase(
    private val dayRepository: DayRepository
) {
    suspend operator fun invoke(section: Section): Result<Unit> = runCatching {
        require(section.name.isNotBlank()) { "اسم الفقرة لا يمكن أن يكون فارغاً" }
        dayRepository.updateSection(section)
    }
}

class ReorderSectionsUseCase(
    private val dayRepository: DayRepository
) {
    suspend operator fun invoke(orderedIds: List<Int>): Result<Unit> = runCatching {
        dayRepository.reorderSections(orderedIds)
    }
}

class ResetSectionsToDefaultUseCase(
    private val dayRepository: DayRepository
) {
    suspend operator fun invoke(): Result<Unit> = runCatching {
        dayRepository.resetSectionsToDefault()
    }
}
