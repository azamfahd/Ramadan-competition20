package com.example.data.repository

import com.example.data.local.dao.ContestantDao
import com.example.data.local.dao.ScoreTransactionDao
import com.example.data.local.dao.SectionDao
import com.example.data.local.dao.SessionAnswerDao
import com.example.data.local.dao.TeamDao
import com.example.data.mapper.ContestantMapper
import com.example.data.mapper.TeamMapper
import com.example.domain.model.Contestant
import com.example.domain.model.DayReport
import com.example.domain.model.SectionBreakdown
import com.example.domain.model.Team
import com.example.domain.model.TeamDayTotal
import com.example.domain.repository.LeaderboardRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map

class LeaderboardRepositoryImpl(
    private val teamDao: TeamDao,
    private val contestantDao: ContestantDao,
    private val sessionDao: SessionAnswerDao,
    private val txDao: ScoreTransactionDao,
    private val sectionDao: SectionDao,
    private val teamMapper: TeamMapper = TeamMapper(),
    private val contestantMapper: ContestantMapper = ContestantMapper()
) : LeaderboardRepository {

    override fun observeTeamLeaderboard(): Flow<List<Team>> =
        teamDao.observeAllOrderedByPoints()
            .map { list -> list.map(teamMapper::toDomain) }
            .flowOn(Dispatchers.Default)

    override fun observeContestantLeaderboard(): Flow<List<Contestant>> =
        contestantDao.observeAllOrderedByPoints()
            .map { list -> list.map(contestantMapper::toDomain) }
            .flowOn(Dispatchers.Default)

    override fun observeDayReport(dayId: Int): Flow<DayReport> = combine(
        teamDao.observeAll(),
        sessionDao.observeDaySectionTotals(dayId),
        txDao.observeTeamDayTotals(dayId),
        sectionDao.observeAll()
    ) { teams, sectionTotals, dayTotals, dbSections ->
        val teamsDomain = teams.map(teamMapper::toDomain)
        val dayByTeam = dayTotals.associate { it.team_id to it.dayPoints }

        val teamDayTotals = teamsDomain.map { team ->
            TeamDayTotal(
                team = team,
                dayPoints = dayByTeam[team.id] ?: 0,
                totalPoints = team.totalPoints
            )
        }

        val fallbackNames = mapOf(
            1 to "الفقرة 1 — جماعية",
            2 to "الفقرة 2 — فردية",
            3 to "الفقرة 3 — تخمين",
            4 to "الفقرة 4 — حرة",
            5 to "الفقرة 5 — صح/خطأ",
            6 to "الفقرة 6 — ترتيب",
            7 to "الفقرة 7 — السرعة",
            8 to "الفقرة 8 — التحويل",
            9 to "الفقرة 9 — الختامية"
        )
        val dbNameMap = dbSections.associate { it.id to "الفقرة ${it.id} — ${it.name}" }
        val sectionTotalMap = sectionTotals.associate { (it.section_id to it.team_id) to it.total }

        val teamA = teamsDomain.getOrNull(0)
        val teamB = teamsDomain.getOrNull(1)
        val orderedIds = if (dbSections.isNotEmpty()) dbSections.map { it.id } else (1..9).toList()

        val sections = orderedIds.map { secId ->
            val a = teamA?.let { sectionTotalMap[secId to it.id] } ?: 0
            val b = teamB?.let { sectionTotalMap[secId to it.id] } ?: 0
            SectionBreakdown(
                sectionId = secId,
                sectionName = dbNameMap[secId] ?: fallbackNames[secId] ?: "فقرة $secId",
                teamATotal = a,
                teamBTotal = b
            )
        }

        DayReport(dayId = dayId, teams = teamDayTotals, sections = sections)
    }.flowOn(Dispatchers.Default)
}
