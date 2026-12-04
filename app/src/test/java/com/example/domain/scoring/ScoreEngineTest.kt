package com.example.domain.scoring

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.db.AppDatabase
import com.example.data.local.entity.ContestantEntity
import com.example.data.local.entity.DayEntity
import com.example.data.local.entity.TeamEntity
import com.example.data.mapper.ScoreTransactionMapper
import com.example.data.repository.ScoreRepositoryImpl
import com.example.data.scoring.ScoreEngineImpl
import com.example.domain.model.ScoreEvent
import com.example.domain.model.ScoreResult
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ScoreEngineTest {

    private lateinit var db: AppDatabase
    private lateinit var engine: ScoreEngineImpl
    private lateinit var scoreRepository: ScoreRepositoryImpl
    private lateinit var mapper: ScoreTransactionMapper

    @Before
    fun setup() = runTest {
        db = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext(),
            AppDatabase::class.java
        ).allowMainThreadQueries().build()

        mapper = ScoreTransactionMapper()
        engine = ScoreEngineImpl(
            db = db,
            scoreDao = db.scoreTransactionDao(),
            teamDao = db.teamDao(),
            contestantDao = db.contestantDao(),
            transferDao = db.transferDao(),
            mapper = mapper
        )
        scoreRepository = ScoreRepositoryImpl(
            transactionDao = db.scoreTransactionDao(),
            teamDao = db.teamDao(),
            mapper = mapper
        )

        // Seed day, teams, and contestant
        db.dayDao().insertAll(listOf(DayEntity(id = 1, title = "اليوم 1", status = "pending")))
        db.teamDao().insert(TeamEntity(id = 1, name = "فريق أ", color = "#1976D2"))
        db.teamDao().insert(TeamEntity(id = 2, name = "فريق ب", color = "#D32F2F"))
        db.contestantDao().insert(
            ContestantEntity(id = 1, name = "أحمد", teamId = 1, totalPoints = 0, isActive = true)
        )
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun `correctAnswer creates two transactions and updates team and contestant totals`() = runTest {
        val event = ScoreEvent.CorrectAnswer(
            dayId = 1,
            sectionId = 1,
            questionId = 10,
            contestantId = 1,
            teamId = 1,
            points = 2,
            reason = "إجابة صحيحة"
        )
        val result = engine.apply(event)

        assertTrue(result is ScoreResult.Success)
        val success = result as ScoreResult.Success
        assertEquals(2, success.transactions.size)
        assertEquals(4, success.totalDelta)

        assertEquals(2, scoreRepository.observeTeamTotal(1).first())
        assertEquals(2, scoreRepository.observeContestantTotal(1).first())
        assertEquals(2, db.teamDao().getById(1)?.totalPoints)
        assertEquals(2, db.contestantDao().getById(1)?.totalPoints)
    }

    @Test
    fun `wrongAnswer decreases both team and contestant totals`() = runTest {
        val event = ScoreEvent.WrongAnswer(
            dayId = 1,
            sectionId = 1,
            questionId = 11,
            contestantId = 1,
            teamId = 1,
            penalty = -1,
            reason = "إجابة خاطئة"
        )
        val result = engine.apply(event)

        assertTrue(result is ScoreResult.Success)
        assertEquals(-1, scoreRepository.observeContestantTotal(1).first())
        assertEquals(-1, scoreRepository.observeTeamTotal(1).first())
    }

    @Test
    fun `teamBonus only affects target team`() = runTest {
        val event = ScoreEvent.TeamBonus(
            dayId = 1,
            sectionId = 1,
            teamId = 1,
            points = 10,
            reason = "أجاب الجميع"
        )
        val result = engine.apply(event)

        assertTrue(result is ScoreResult.Success)
        assertEquals(10, scoreRepository.observeTeamTotal(1).first())
        assertEquals(0, scoreRepository.observeTeamTotal(2).first())
    }

    @Test
    fun `transfer moves points between teams and records transfer`() = runTest {
        val event = ScoreEvent.Transfer(
            dayId = 1,
            sectionId = 3,
            fromTeamId = 1,
            toTeamId = 2,
            points = 3,
            reason = "تخمين خاطئ"
        )
        val result = engine.apply(event)

        assertTrue(result is ScoreResult.Success)
        assertEquals(-3, scoreRepository.observeTeamTotal(1).first())
        assertEquals(3, scoreRepository.observeTeamTotal(2).first())
        assertEquals(1, db.transferDao().observeByDay(1).first().size)
    }

    @Test
    fun `manualAdjustment updates both team and contestant`() = runTest {
        val event = ScoreEvent.ManualAdjustment(
            dayId = 1,
            sectionId = 5,
            teamId = 1,
            contestantId = 1,
            delta = 5,
            reason = "تصحيح يدوي"
        )
        val result = engine.apply(event)

        assertTrue(result is ScoreResult.Success)
        assertEquals(5, scoreRepository.observeTeamTotal(1).first())
        assertEquals(5, scoreRepository.observeContestantTotal(1).first())
    }

    @Test
    fun `manualAdjustment team only updates only team`() = runTest {
        val event = ScoreEvent.ManualAdjustment(
            dayId = 1,
            sectionId = 5,
            teamId = 2,
            contestantId = null,
            delta = -4,
            reason = "خصم إداري"
        )
        val result = engine.apply(event)

        assertTrue(result is ScoreResult.Success)
        assertEquals(-4, scoreRepository.observeTeamTotal(2).first())
        assertEquals(0, scoreRepository.observeContestantTotal(1).first())
    }

    @Test
    fun `reverse undoes contestant transaction while leaving team points intact`() = runTest {
        val applyResult = engine.apply(
            ScoreEvent.CorrectAnswer(
                dayId = 1,
                sectionId = 1,
                questionId = 10,
                contestantId = 1,
                teamId = 1,
                points = 2,
                reason = "إجابة صحيحة"
            )
        ) as ScoreResult.Success

        val contestantTxId = applyResult.transactions.first { it.contestantId == 1 }.id
        val reverseResult = engine.reverse(contestantTxId, "خطأ في الإدخال")

        assertTrue(reverseResult is ScoreResult.Success)
        assertEquals(0, scoreRepository.observeContestantTotal(1).first())
        assertEquals(2, scoreRepository.observeTeamTotal(1).first())
    }

    @Test
    fun `reverse already reversed transaction returns failure`() = runTest {
        val applyResult = engine.apply(
            ScoreEvent.TeamBonus(
                dayId = 1,
                sectionId = 1,
                teamId = 1,
                points = 10,
                reason = "مكافأة"
            )
        ) as ScoreResult.Success

        val txId = applyResult.transactions.first().id

        val first = engine.reverse(txId, "أول تراجع")
        val second = engine.reverse(txId, "ثاني تراجع")

        assertTrue(first is ScoreResult.Success)
        assertTrue(second is ScoreResult.Failure)
    }

    @Test
    fun `reverse non existent transaction returns failure`() = runTest {
        val result = engine.reverse(9999L, "غير موجود")
        assertTrue(result is ScoreResult.Failure)
    }

    @Test
    fun `apply invalid transfer to same team returns failure and writes nothing`() = runTest {
        val result = engine.apply(
            ScoreEvent.Transfer(
                dayId = 1,
                sectionId = 3,
                fromTeamId = 1,
                toTeamId = 1,
                points = 3,
                reason = "خاطئ"
            )
        )

        assertTrue(result is ScoreResult.Failure)
        assertEquals(0, scoreRepository.observeTeamTotal(1).first())
        assertEquals(0, scoreRepository.observeDayTransactions(1).first().size)
    }

    @Test
    fun `correctAnswer with negative points returns failure`() = runTest {
        val result = engine.apply(
            ScoreEvent.CorrectAnswer(
                dayId = 1,
                sectionId = 1,
                questionId = 10,
                contestantId = 1,
                teamId = 1,
                points = -5,
                reason = "خاطئ"
            )
        )

        assertTrue(result is ScoreResult.Failure)
        assertEquals(0, scoreRepository.observeTeamTotal(1).first())
    }

    @Test
    fun `wrongAnswer with positive penalty returns failure`() = runTest {
        val result = engine.apply(
            ScoreEvent.WrongAnswer(
                dayId = 1,
                sectionId = 1,
                questionId = 10,
                contestantId = 1,
                teamId = 1,
                penalty = 5,
                reason = "خاطئ"
            )
        )

        assertTrue(result is ScoreResult.Failure)
        assertEquals(0, scoreRepository.observeTeamTotal(1).first())
    }
}
