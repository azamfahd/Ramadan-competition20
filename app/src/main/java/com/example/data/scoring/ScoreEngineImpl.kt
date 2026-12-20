package com.example.data.scoring

import androidx.room.withTransaction
import com.example.data.local.dao.ContestantDao
import com.example.data.local.dao.ScoreTransactionDao
import com.example.data.local.dao.TeamDao
import com.example.data.local.dao.TransferDao
import com.example.data.local.db.AppDatabase
import com.example.data.local.entity.ScoreTransactionEntity
import com.example.data.local.entity.TransferEntity
import com.example.data.mapper.ScoreTransactionMapper
import com.example.domain.model.ScoreEvent
import com.example.domain.model.ScoreResult
import com.example.domain.scoring.ScoreEngine
import com.example.domain.scoring.ScoringRules
import kotlinx.coroutines.CancellationException

class ScoreEngineImpl(
    private val db: AppDatabase,
    private val scoreDao: ScoreTransactionDao,
    private val teamDao: TeamDao,
    private val contestantDao: ContestantDao,
    private val transferDao: TransferDao,
    private val mapper: ScoreTransactionMapper
) : ScoreEngine {

    override suspend fun apply(event: ScoreEvent): ScoreResult {
        return try {
            db.withTransaction {
                val entities = event.toEntities()

                if (event is ScoreEvent.Transfer) {
                    transferDao.insert(
                        TransferEntity(
                            dayId = event.dayId,
                            sectionId = event.sectionId,
                            fromTeamId = event.fromTeamId,
                            toTeamId = event.toTeamId,
                            points = event.points,
                            reason = event.reason,
                            relatedAnswerId = event.relatedAnswerId
                        )
                    )
                }

                val inserted = entities.map { entity ->
                    val id = scoreDao.insert(entity)
                    entity.copy(id = id)
                }

                inserted.mapNotNull { it.teamId }
                    .distinct()
                    .forEach { teamDao.recalculateTotal(it) }

                inserted.mapNotNull { it.contestantId }
                    .distinct()
                    .forEach { contestantDao.recalculateTotal(it) }

                ScoreResult.Success(inserted.map { mapper.toDomain(it) })
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            ScoreResult.Failure(
                message = e.message ?: "فشل تسجيل النقاط",
                cause = e
            )
        }
    }

    override suspend fun reverse(
        transactionId: Long,
        reason: String
    ): ScoreResult {
        return try {
            db.withTransaction {
                val original = scoreDao.getById(transactionId)
                    ?: return@withTransaction ScoreResult.Failure("الحركة غير موجودة")

                if (original.isReversed) {
                    return@withTransaction ScoreResult.Failure("هذه الحركة تم التراجع عنها مسبقًا")
                }

                scoreDao.markReversed(transactionId)

                val inverseEntity = original.copy(
                    id = 0,
                    delta = -original.delta,
                    reason = "${ScoringRules.UNDO_REASON_PREFIX}$reason (حركة #$transactionId)",
                    isReversed = false,
                    createdAt = System.currentTimeMillis()
                )
                val inverseId = scoreDao.insert(inverseEntity)

                original.teamId?.let { teamDao.recalculateTotal(it) }
                original.contestantId?.let { contestantDao.recalculateTotal(it) }

                ScoreResult.Success(
                    listOf(mapper.toDomain(inverseEntity.copy(id = inverseId)))
                )
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            ScoreResult.Failure(
                message = e.message ?: "فشل التراجع",
                cause = e
            )
        }
    }

    private fun ScoreEvent.toEntities(): List<ScoreTransactionEntity> =
        when (this) {
            is ScoreEvent.CorrectAnswer -> buildList {
                require(points > 0) { "نقاط الإجابة الصحيحة يجب أن تكون موجبة" }
                require(contestantId != null || teamId != null) {
                    "يجب تحديد متسابق أو فريق على الأقل"
                }
                contestantId?.let {
                    add(
                        ScoreTransactionEntity(
                            dayId = dayId,
                            sectionId = sectionId,
                            teamId = teamId,
                            contestantId = it,
                            delta = points,
                            reason = "$reason (متسابق)",
                            relatedAnswerId = relatedAnswerId
                        )
                    )
                }
                teamId?.let {
                    add(
                        ScoreTransactionEntity(
                            dayId = dayId,
                            sectionId = sectionId,
                            teamId = it,
                            contestantId = null,
                            delta = points,
                            reason = "$reason (فريق)",
                            relatedAnswerId = relatedAnswerId
                        )
                    )
                }
            }

            is ScoreEvent.WrongAnswer -> buildList {
                require(penalty < 0) { "خصم الإجابة الخاطئة يجب أن يكون سالبًا" }
                require(contestantId != null || teamId != null) {
                    "يجب تحديد متسابق أو فريق على الأقل"
                }
                contestantId?.let {
                    add(
                        ScoreTransactionEntity(
                            dayId = dayId,
                            sectionId = sectionId,
                            teamId = teamId,
                            contestantId = it,
                            delta = penalty,
                            reason = "$reason (متسابق)",
                            relatedAnswerId = relatedAnswerId
                        )
                    )
                }
                teamId?.let {
                    add(
                        ScoreTransactionEntity(
                            dayId = dayId,
                            sectionId = sectionId,
                            teamId = it,
                            contestantId = null,
                            delta = penalty,
                            reason = "$reason (فريق)",
                            relatedAnswerId = relatedAnswerId
                        )
                    )
                }
            }

            is ScoreEvent.TeamBonus -> listOf(
                ScoreTransactionEntity(
                    dayId = dayId,
                    sectionId = sectionId,
                    teamId = teamId,
                    contestantId = null,
                    delta = points,
                    reason = reason,
                    relatedAnswerId = relatedAnswerId
                )
            )

            is ScoreEvent.Transfer -> {
                require(points > 0) { "نقاط التحويل يجب أن تكون موجبة" }
                require(fromTeamId != toTeamId) { "لا يمكن التحويل لنفس الفريق" }
                listOf(
                    ScoreTransactionEntity(
                        dayId = dayId,
                        sectionId = sectionId,
                        teamId = fromTeamId,
                        contestantId = null,
                        delta = -points,
                        reason = "تحويل خارج: $reason",
                        relatedAnswerId = relatedAnswerId
                    ),
                    ScoreTransactionEntity(
                        dayId = dayId,
                        sectionId = sectionId,
                        teamId = toTeamId,
                        contestantId = null,
                        delta = points,
                        reason = "تحويل داخل: $reason",
                        relatedAnswerId = relatedAnswerId
                    )
                )
            }

            is ScoreEvent.ManualAdjustment -> buildList {
                contestantId?.let {
                    add(
                        ScoreTransactionEntity(
                            dayId = dayId,
                            sectionId = sectionId,
                            teamId = teamId,
                            contestantId = it,
                            delta = delta,
                            reason = "$reason (متسابق)"
                        )
                    )
                }
                if (teamId != null) {
                    add(
                        ScoreTransactionEntity(
                            dayId = dayId,
                            sectionId = sectionId,
                            teamId = teamId,
                            contestantId = null,
                            delta = delta,
                            reason = if (contestantId != null) "$reason (فريق)" else reason
                        )
                    )
                }
            }
        }
}
