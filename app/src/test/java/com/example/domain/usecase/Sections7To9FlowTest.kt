package com.example.domain.usecase

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.db.AppDatabase
import com.example.data.local.entity.DayEntity
import com.example.data.local.entity.QuestionEntity
import com.example.data.local.entity.SectionEntity
import com.example.data.local.entity.TeamEntity
import com.example.data.mapper.ScoreTransactionMapper
import com.example.data.mapper.SessionAnswerMapper
import com.example.data.repository.SessionRepositoryImpl
import com.example.data.scoring.ScoreEngineImpl
import com.example.domain.usecase.session.SubmitSection7ResultUseCase
import com.example.domain.usecase.session.SubmitSection8QuranResultUseCase
import com.example.domain.usecase.session.SubmitSection8TransferUseCase
import com.example.domain.usecase.session.SubmitSection9ResultUseCase
import com.example.domain.usecase.session.UndoLastAnswerUseCase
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
@Config(sdk = [34])
class Sections7To9FlowTest {

    private lateinit var db: AppDatabase
    private lateinit var submitSection7: SubmitSection7ResultUseCase
    private lateinit var submitSection8Quran: SubmitSection8QuranResultUseCase
    private lateinit var submitSection8Transfer: SubmitSection8TransferUseCase
    private lateinit var submitSection9: SubmitSection9ResultUseCase
    private lateinit var undoLastAnswer: UndoLastAnswerUseCase

    @Before
    fun setup() = runTest {
        db = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext(),
            AppDatabase::class.java
        ).allowMainThreadQueries().build()

        val scoreEngine = ScoreEngineImpl(
            db = db,
            scoreDao = db.scoreTransactionDao(),
            teamDao = db.teamDao(),
            contestantDao = db.contestantDao(),
            transferDao = db.transferDao(),
            mapper = ScoreTransactionMapper()
        )
        val sessionRepo = SessionRepositoryImpl(
            db = db,
            sessionAnswerDao = db.sessionAnswerDao(),
            orderSubmissionDao = db.orderSubmissionDao(),
            scoreTransactionDao = db.scoreTransactionDao(),
            scoreEngine = scoreEngine,
            mapper = SessionAnswerMapper(),
            questionDao = db.questionDao(),
            transferDao = db.transferDao()
        )

        submitSection7 = SubmitSection7ResultUseCase(sessionRepo)
        submitSection8Quran = SubmitSection8QuranResultUseCase(sessionRepo)
        submitSection8Transfer = SubmitSection8TransferUseCase(sessionRepo)
        submitSection9 = SubmitSection9ResultUseCase(sessionRepo)
        undoLastAnswer = UndoLastAnswerUseCase(sessionRepo)

        db.dayDao().insertAll(listOf(DayEntity(id = 1, title = "اليوم 1", status = "in_progress")))
        db.sectionDao().insertAll(
            listOf(
                SectionEntity(id = 7, name = "السؤال المشترك والسرعة", description = "سرعة", type = "SPEED"),
                SectionEntity(id = 8, name = "الفقرة القرآنية", description = "قرآن", type = "QURAN_COLLECTIVE"),
                SectionEntity(id = 9, name = "الفقرة الختامية المفتوحة", description = "ختامي", type = "FINAL")
            )
        )
        db.teamDao().insert(TeamEntity(id = 1, name = "الهلال", color = "#0B6E4F"))
        db.teamDao().insert(TeamEntity(id = 2, name = "النور", color = "#B8860B"))

        db.questionDao().insertAll(
            listOf(
                QuestionEntity(id = 71, sectionId = 7, text = "سؤال السرعة", answer = "ج7", points = 4, questionType = "SHARED"),
                QuestionEntity(id = 81, sectionId = 8, text = "آية الصيام", answer = "البقرة 183", points = 3, questionType = "QURAN"),
                QuestionEntity(id = 91, sectionId = 9, text = "سؤال ختامي", answer = "تحليل", points = 10, questionType = "OPEN")
            )
        )
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun `section 7 speed award marks question used and undoes cleanly`() = runTest {
        submitSection7(dayId = 1, questionId = 71, teamId = 1, isCorrect = true, pointsAwarded = 4).getOrThrow()

        assertEquals(4, db.teamDao().getById(1)!!.totalPoints)
        assertTrue(db.questionDao().getById(71)!!.isUsed)

        undoLastAnswer(dayId = 1).getOrThrow()
        assertEquals(0, db.teamDao().getById(1)!!.totalPoints)
        assertFalse(db.questionDao().getById(71)!!.isUsed)
    }

    @Test
    fun `section 8 quranic round and optional transfer update balances accurately`() = runTest {
        submitSection8Quran(dayId = 1, questionId = 81, teamId = 1, isCorrect = true, pointsAwarded = 3).getOrThrow()
        submitSection8Quran(dayId = 1, questionId = 81, teamId = 2, isCorrect = true, pointsAwarded = 2).getOrThrow()

        assertEquals(3, db.teamDao().getById(1)!!.totalPoints)
        assertEquals(2, db.teamDao().getById(2)!!.totalPoints)

        // Optional transfer from team 2 -> team 1
        submitSection8Transfer(dayId = 1, fromTeamId = 2, toTeamId = 1, points = 2).getOrThrow()
        assertEquals(5, db.teamDao().getById(1)!!.totalPoints)
        assertEquals(0, db.teamDao().getById(2)!!.totalPoints)
    }

    @Test
    fun `section 9 final open awards flexible evaluation points`() = runTest {
        submitSection9(dayId = 1, questionId = 91, teamId = 2, isCorrect = true, pointsAwarded = 8).getOrThrow()
        assertEquals(8, db.teamDao().getById(2)!!.totalPoints)
        assertTrue(db.questionDao().getById(91)!!.isUsed)
    }
}
