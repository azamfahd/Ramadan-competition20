package com.example.data.repository

import com.example.data.local.dao.ContestantDao
import com.example.data.local.dao.DayDao
import com.example.data.local.dao.QuestionDao
import com.example.data.local.dao.SectionDao
import com.example.data.local.dao.SessionAnswerDao
import com.example.data.local.dao.TeamDao
import com.example.data.mapper.ContestantMapper
import com.example.data.mapper.TeamMapper
import com.example.domain.model.AnalyticsSummary
import com.example.domain.model.ContestantAnalytics
import com.example.domain.model.DayScorePoint
import com.example.domain.model.DayStatus
import com.example.domain.model.SectionBreakdown
import com.example.domain.model.TeamAnalytics
import com.example.domain.repository.AnalyticsRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn

class AnalyticsRepositoryImpl(
    private val teamDao: TeamDao,
    private val contestantDao: ContestantDao,
    private val dayDao: DayDao,
    private val sectionDao: SectionDao,
    private val questionDao: QuestionDao,
    private val sessionAnswerDao: SessionAnswerDao,
    private val teamMapper: TeamMapper = TeamMapper(),
    private val contestantMapper: ContestantMapper = ContestantMapper()
) : AnalyticsRepository {

    override fun observeAnalytics(): Flow<AnalyticsSummary> {
        val metaFlow = combine(
            teamDao.observeAll(),
            contestantDao.observeAll(),
            dayDao.observeAll(),
            sectionDao.observeAll()
        ) { teams, contestants, days, sections ->
            MetaBundle(teams, contestants, days, sections)
        }

        return combine(
            metaFlow,
            questionDao.observeAll(),
            sessionAnswerDao.observeAll()
        ) { meta, questions, answers ->
            val teams = meta.teams.map(teamMapper::toDomain)
            val contestants = meta.contestants.map(contestantMapper::toDomain)
            val teamA = teams.getOrNull(0)
            val teamB = teams.getOrNull(1)
            val teamMap = teams.associateBy { it.id }
            val sectionNameMap = meta.sections.associate { it.id to it.name }

            val totalQuestions = questions.size
            val usedQuestions = questions.count { it.isUsed }
            val totalAnswers = answers.size
            val correctAnswers = answers.count { it.isCorrect }
            val wrongAnswers = totalAnswers - correctAnswers
            val completedDays = meta.days.count {
                DayStatus.fromDb(it.status) == DayStatus.COMPLETED
            }
            val totalPointsAwarded = answers.sumOf { it.pointsAwarded }

            val answersByDay = answers.groupBy { it.dayId }
            val answersByTeam = answers.groupBy { it.teamId }
            val answersByContestant = answers.filter { it.contestantId != null }.groupBy { it.contestantId }
            val answersBySection = answers.groupBy { it.sectionId }

            val dayTeamPoints: Map<Int, Map<Int, Int>> = answersByDay.mapValues { (_, dayList) ->
                val map = HashMap<Int, Int>(4)
                for (a in dayList) {
                    val tId = a.teamId ?: continue
                    map[tId] = (map[tId] ?: 0) + a.pointsAwarded
                }
                map
            }

            val activeDayIds = meta.days
                .filter { DayStatus.fromDb(it.status) != DayStatus.PENDING || it.id in answersByDay }
                .map { it.id }
                .sorted()

            var runningA = 0
            var runningB = 0
            val dayProgression = activeDayIds.map { dayId ->
                val teamPts = dayTeamPoints[dayId].orEmpty()
                val ptsA = teamA?.let { teamPts[it.id] } ?: 0
                val ptsB = teamB?.let { teamPts[it.id] } ?: 0
                runningA += ptsA
                runningB += ptsB
                DayScorePoint(
                    dayId = dayId,
                    teamAPoints = ptsA,
                    teamBPoints = ptsB,
                    teamACumulative = runningA,
                    teamBCumulative = runningB
                )
            }

            val teamAnalytics = teams.map { team ->
                val teamAnswers = answersByTeam[team.id].orEmpty()
                val tTotal = teamAnswers.size
                val tCorrect = teamAnswers.count { it.isCorrect }
                val tWrong = tTotal - tCorrect
                val acc = if (tTotal > 0) (tCorrect * 100) / tTotal else 0

                val opponentId = teams.firstOrNull { it.id != team.id }?.id
                var wins = 0
                var ties = 0
                var bestDayId: Int? = null
                var bestDayPts = Int.MIN_VALUE

                activeDayIds.forEach { dId ->
                    val dAns = answersByDay[dId]
                    val teamPts = dayTeamPoints[dId].orEmpty()
                    val myPts = teamPts[team.id] ?: 0
                    val oppPts = opponentId?.let { teamPts[it] } ?: 0
                    if (!dAns.isNullOrEmpty()) {
                        if (myPts > oppPts) wins++
                        else if (myPts == oppPts) ties++
                    }
                    if (myPts > bestDayPts) {
                        bestDayPts = myPts
                        bestDayId = dId
                    }
                }

                val avg = if (activeDayIds.isNotEmpty()) {
                    team.totalPoints.toDouble() / activeDayIds.size
                } else 0.0

                TeamAnalytics(
                    team = team,
                    totalAnswers = tTotal,
                    correctAnswers = tCorrect,
                    wrongAnswers = tWrong,
                    accuracyPercent = acc,
                    winsCount = wins,
                    tiesCount = ties,
                    averageDailyPoints = avg,
                    bestDayId = bestDayId,
                    bestDayPoints = if (bestDayPts == Int.MIN_VALUE) 0 else bestDayPts
                )
            }

            val topContestants = contestants
                .sortedByDescending { it.totalPoints }
                .map { c ->
                    val cAnswers = answersByContestant[c.id].orEmpty()
                    val total = cAnswers.size
                    val correct = cAnswers.count { it.isCorrect }
                    val acc = if (total > 0) (correct * 100) / total else 0
                    val bestSecId = cAnswers
                        .groupBy { it.sectionId }
                        .maxByOrNull { (_, list) -> list.sumOf { it.pointsAwarded } }
                        ?.key
                    ContestantAnalytics(
                        contestant = c,
                        teamName = teamMap[c.teamId]?.name ?: "فريق ${c.teamId}",
                        totalAnswers = total,
                        correctAnswers = correct,
                        accuracyPercent = acc,
                        bestSectionName = bestSecId?.let { sectionNameMap[it] ?: "فقرة $it" }
                    )
                }

            val orderedSectionIds = if (meta.sections.isNotEmpty()) meta.sections.map { it.id } else (1..9).toList()
            val sectionComparisons = orderedSectionIds.map { secId ->
                val secAnswers = answersBySection[secId].orEmpty()
                var aPts = 0
                var bPts = 0
                val teamAId = teamA?.id
                val teamBId = teamB?.id
                for (ans in secAnswers) {
                    if (teamAId != null && ans.teamId == teamAId) aPts += ans.pointsAwarded
                    else if (teamBId != null && ans.teamId == teamBId) bPts += ans.pointsAwarded
                }
                SectionBreakdown(
                    sectionId = secId,
                    sectionName = sectionNameMap[secId] ?: "فقرة $secId",
                    teamATotal = aPts,
                    teamBTotal = bPts
                )
            }

            AnalyticsSummary(
                totalQuestions = totalQuestions,
                usedQuestions = usedQuestions,
                totalAnswers = totalAnswers,
                correctAnswers = correctAnswers,
                wrongAnswers = wrongAnswers,
                completedDays = completedDays,
                totalPointsAwarded = totalPointsAwarded,
                teamAnalytics = teamAnalytics,
                topContestants = topContestants,
                dayProgression = dayProgression,
                sectionComparisons = sectionComparisons
            )
        }.flowOn(Dispatchers.Default)
    }

    private data class MetaBundle(
        val teams: List<com.example.data.local.entity.TeamEntity>,
        val contestants: List<com.example.data.local.entity.ContestantEntity>,
        val days: List<com.example.data.local.entity.DayEntity>,
        val sections: List<com.example.data.local.entity.SectionEntity>
    )
}
