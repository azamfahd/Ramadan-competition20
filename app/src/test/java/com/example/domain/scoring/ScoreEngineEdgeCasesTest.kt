package com.example.domain.scoring

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.db.AppDatabase
import com.example.data.local.entity.DayEntity
import com.example.data.local.entity.TeamEntity
import com.example.data.mapper.ScoreTransactionMapper
import com.example.data.scoring.ScoreEngineImpl
import com.example.domain.model.ScoreEvent
import com.example.domain.model.ScoreResult
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ScoreEngineEdgeCasesTest {

    private lateinit var db: AppDatabase
    private lateinit var engine: ScoreEngineImpl

    @Before
    fun setup() = runTest {
        db = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext(),
            AppDatabase::class.java
        ).allowMainThreadQueries().build()

        engine = ScoreEngineImpl(
            db = db,
            scoreDao = db.scoreTransactionDao(),
            teamDao = db.teamDao(),
            contestantDao = db.contestantDao(),
            transferDao = db.transferDao(),
            mapper = ScoreTransactionMapper()
        )

        db.dayDao().insertAll(listOf(DayEntity(id = 1, title = "اليوم 1", status = "in_progress")))
        db.teamDao().insert(TeamEntity(id = 1, name = "A", color = "#0B6E4F"))
        db.teamDao().insert(TeamEntity(id = 2, name = "B", color = "#B8860B"))
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun transfer_sameTeam_shouldFail() = runTest {
        val result = engine.apply(
            ScoreEvent.Transfer(
                dayId = 1,
                sectionId = 3,
                fromTeamId = 1,
                toTeamId = 1,
                points = 3,
                reason = "test"
            )
        )
        assertTrue(result is ScoreResult.Failure)
    }

    @Test
    fun transfer_nonPositivePoints_shouldFail() = runTest {
        val result = engine.apply(
            ScoreEvent.Transfer(
                dayId = 1,
                sectionId = 3,
                fromTeamId = 1,
                toTeamId = 2,
                points = 0,
                reason = "test"
            )
        )
        assertTrue(result is ScoreResult.Failure)
    }

    @Test
    fun correctAnswer_zeroPoints_shouldFail() = runTest {
        val result = engine.apply(
            ScoreEvent.CorrectAnswer(
                dayId = 1,
                sectionId = 1,
                questionId = 1,
                contestantId = null,
                teamId = 1,
                points = 0,
                reason = "test"
            )
        )
        assertTrue(result is ScoreResult.Failure)
    }

    @Test
    fun wrongAnswer_positivePenalty_shouldFail() = runTest {
        val result = engine.apply(
            ScoreEvent.WrongAnswer(
                dayId = 1,
                sectionId = 1,
                questionId = 1,
                contestantId = null,
                teamId = 1,
                penalty = 5,
                reason = "test"
            )
        )
        assertTrue(result is ScoreResult.Failure)
    }

    @Test
    fun manualAdjustment_noTarget_shouldFail() {
        var threw = false
        try {
            ScoreEvent.ManualAdjustment(
                dayId = 1,
                sectionId = 1,
                teamId = null,
                contestantId = null,
                delta = 5,
                reason = "test"
            )
        } catch (_: IllegalArgumentException) {
            threw = true
        }
        assertTrue(threw)
    }

    @Test
    fun reverse_alreadyReversedTransaction_shouldFail() = runTest {
        val applied = engine.apply(
            ScoreEvent.TeamBonus(
                dayId = 1,
                sectionId = 6,
                teamId = 1,
                points = 6,
                reason = "ترتيب"
            )
        ) as ScoreResult.Success
        val txId = applied.transactions.first().id

        val firstReverse = engine.reverse(txId)
        assertTrue(firstReverse is ScoreResult.Success)

        val secondReverse = engine.reverse(txId)
        assertTrue(secondReverse is ScoreResult.Failure)
    }
}
