package com.example.domain.usecase

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.db.AppDatabase
import com.example.data.local.entity.DayEntity
import com.example.data.local.entity.TeamEntity
import com.example.data.mapper.ContestantMapper
import com.example.data.mapper.ScoreTransactionMapper
import com.example.data.mapper.TeamMapper
import com.example.data.repository.ContestantRepositoryImpl
import com.example.data.repository.TeamRepositoryImpl
import com.example.data.scoring.ScoreEngineImpl
import com.example.domain.model.ScoreEvent
import com.example.domain.usecase.contestant.AddContestantUseCase
import com.example.domain.usecase.contestant.DeleteContestantUseCase
import com.example.domain.usecase.contestant.GetContestantsUseCase
import com.example.domain.usecase.contestant.SetLeaderUseCase
import com.example.domain.usecase.team.GetTeamUseCase
import com.example.domain.usecase.team.UpdateTeamUseCase
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ContestantManagementTest {

    private lateinit var db: AppDatabase
    private lateinit var teamRepository: TeamRepositoryImpl
    private lateinit var contestantRepository: ContestantRepositoryImpl
    private lateinit var addContestant: AddContestantUseCase
    private lateinit var deleteContestant: DeleteContestantUseCase
    private lateinit var setLeader: SetLeaderUseCase
    private lateinit var getContestants: GetContestantsUseCase
    private lateinit var getTeam: GetTeamUseCase
    private lateinit var updateTeam: UpdateTeamUseCase
    private lateinit var scoreEngine: ScoreEngineImpl

    @Before
    fun setup() = runTest {
        db = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext(),
            AppDatabase::class.java
        ).allowMainThreadQueries().build()

        teamRepository = TeamRepositoryImpl(db.teamDao(), TeamMapper())
        contestantRepository = ContestantRepositoryImpl(
            db = db,
            contestantDao = db.contestantDao(),
            scoreDao = db.scoreTransactionDao(),
            mapper = ContestantMapper()
        )
        addContestant = AddContestantUseCase(contestantRepository)
        deleteContestant = DeleteContestantUseCase(contestantRepository)
        setLeader = SetLeaderUseCase(contestantRepository)
        getContestants = GetContestantsUseCase(contestantRepository)
        getTeam = GetTeamUseCase(teamRepository)
        updateTeam = UpdateTeamUseCase(teamRepository)
        scoreEngine = ScoreEngineImpl(
            db = db,
            scoreDao = db.scoreTransactionDao(),
            teamDao = db.teamDao(),
            contestantDao = db.contestantDao(),
            transferDao = db.transferDao(),
            mapper = ScoreTransactionMapper()
        )

        db.dayDao().insertAll(listOf(DayEntity(id = 1, title = "اليوم 1", status = "pending")))
        db.teamDao().insert(TeamEntity(id = 1, name = "الفريق الأول", color = "#0B6E4F"))
        db.teamDao().insert(TeamEntity(id = 2, name = "الفريق الثاني", color = "#B8860B"))
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun `addContestant assigns sequential display numbers and enforces single leader`() = runTest {
        val firstId = addContestant(teamId = 1, name = "أحمد", isLeader = true).getOrThrow().toInt()
        val secondId = addContestant(teamId = 1, name = "سارة", isLeader = false).getOrThrow().toInt()
        val thirdId = addContestant(teamId = 1, name = "خالد", isLeader = true).getOrThrow().toInt()

        val team1Contestants = getContestants(1).first()
        assertEquals(3, team1Contestants.size)
        assertEquals(listOf(1, 2, 3), team1Contestants.map { it.displayNumber })

        // Only خالد should be leader after adding thirdId as leader
        assertFalse(team1Contestants.first { it.id == firstId }.isLeader)
        assertFalse(team1Contestants.first { it.id == secondId }.isLeader)
        assertTrue(team1Contestants.first { it.id == thirdId }.isLeader)

        // Switching leader to secondId clears thirdId
        setLeader(teamId = 1, contestantId = secondId).getOrThrow()
        val updated = getContestants(1).first()
        assertTrue(updated.first { it.id == secondId }.isLeader)
        assertFalse(updated.first { it.id == thirdId }.isLeader)
    }

    @Test
    fun `addContestant rejects blank name`() = runTest {
        val result = addContestant(teamId = 1, name = "   ", isLeader = false)
        assertTrue(result.isFailure)
    }

    @Test
    fun `deleteContestant succeeds without transactions and fails when contestant has transactions`() = runTest {
        val cleanId = addContestant(teamId = 1, name = "يوسف", isLeader = false).getOrThrow().toInt()
        assertTrue(deleteContestant(cleanId).isSuccess)
        assertTrue(getContestants(1).first().none { it.id == cleanId })

        val scoredId = addContestant(teamId = 1, name = "عمر", isLeader = false).getOrThrow().toInt()
        scoreEngine.apply(
            ScoreEvent.CorrectAnswer(
                dayId = 1,
                sectionId = 1,
                questionId = 1,
                contestantId = scoredId,
                teamId = 1,
                points = 2,
                reason = "إجابة صحيحة"
            )
        )

        val blockedResult = deleteContestant(scoredId)
        assertTrue(blockedResult.isFailure)
        assertEquals(1, getContestants(1).first().count { it.id == scoredId })
    }

    @Test
    fun `updateTeam updates name and color and rejects blank name`() = runTest {
        val team = getTeam(1).first()!!
        assertTrue(updateTeam(team.copy(name = "نسور الهلال", color = "#1565C0")).isSuccess)

        val updated = getTeam(1).first()!!
        assertEquals("نسور الهلال", updated.name)
        assertEquals("#1565C0", updated.color)

        assertTrue(updateTeam(updated.copy(name = "   ")).isFailure)
    }
}
