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
import com.example.domain.usecase.session.GetAnswersForDayUseCase
import com.example.domain.usecase.session.SubmitSection3AnswerUseCase
import com.example.domain.usecase.session.SubmitSection4AnswerUseCase
import com.example.domain.usecase.session.SubmitSection4RoundUseCase
import com.example.domain.usecase.session.SubmitSection5BatchUseCase
import com.example.domain.usecase.session.SubmitSection6CustomResultUseCase
import com.example.domain.usecase.session.SubmitSection6ResultUseCase
import com.example.domain.usecase.session.UndoLastAnswerUseCase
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
@Config(sdk = [34])
class Sections3To6FlowTest {

    private lateinit var db: AppDatabase
    private lateinit var submitSection3: SubmitSection3AnswerUseCase
    private lateinit var submitSection4: SubmitSection4AnswerUseCase
    private lateinit var submitSection4Round: SubmitSection4RoundUseCase
    private lateinit var submitSection5: SubmitSection5BatchUseCase
    private lateinit var submitSection6: SubmitSection6ResultUseCase
    private lateinit var submitSection6Custom: SubmitSection6CustomResultUseCase
    private lateinit var undoLastAnswer: UndoLastAnswerUseCase
    private lateinit var getAnswersForDay: GetAnswersForDayUseCase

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
        val sessionRepository = SessionRepositoryImpl(
            db = db,
            sessionAnswerDao = db.sessionAnswerDao(),
            orderSubmissionDao = db.orderSubmissionDao(),
            scoreTransactionDao = db.scoreTransactionDao(),
            scoreEngine = scoreEngine,
            mapper = SessionAnswerMapper(),
            questionDao = db.questionDao(),
            transferDao = db.transferDao()
        )

        submitSection3 = SubmitSection3AnswerUseCase(sessionRepository)
        submitSection4 = SubmitSection4AnswerUseCase(sessionRepository)
        submitSection4Round = SubmitSection4RoundUseCase(sessionRepository)
        submitSection5 = SubmitSection5BatchUseCase(sessionRepository)
        submitSection6 = SubmitSection6ResultUseCase(sessionRepository)
        submitSection6Custom = SubmitSection6CustomResultUseCase(sessionRepository)
        undoLastAnswer = UndoLastAnswerUseCase(sessionRepository)
        getAnswersForDay = GetAnswersForDayUseCase(sessionRepository)

        db.dayDao().insertAll(listOf(DayEntity(id = 1, title = "اليوم 1", status = "in_progress")))
        db.sectionDao().insertAll(
            listOf(
                SectionEntity(id = 3, name = "تخمين", description = "تخمين", type = "axes"),
                SectionEntity(id = 4, name = "خاصة", description = "حرة", type = "special"),
                SectionEntity(id = 5, name = "صح/خطأ", description = "صح/خطأ", type = "true_false"),
                SectionEntity(id = 6, name = "ترتيب", description = "ترتيب", type = "ordering")
            )
        )
        db.teamDao().insert(TeamEntity(id = 1, name = "الهلال", color = "#0B6E4F"))
        db.teamDao().insert(TeamEntity(id = 2, name = "النور", color = "#B8860B"))

        db.questionDao().insertAll(
            listOf(
                QuestionEntity(id = 31, sectionId = 3, text = "س3 أ", answer = "ج3 أ", points = 3),
                QuestionEntity(id = 32, sectionId = 3, text = "س3 ب", answer = "ج3 ب", points = 3),
                QuestionEntity(id = 41, sectionId = 4, text = "س4", answer = "ج4", points = 5),
                QuestionEntity(id = 51, sectionId = 5, text = "عبارة 1", answer = "صح", points = 1),
                QuestionEntity(id = 52, sectionId = 5, text = "عبارة 2", answer = "خطأ", points = 1),
                QuestionEntity(id = 53, sectionId = 5, text = "عبارة 3", answer = "صح", points = 1),
                QuestionEntity(id = 61, sectionId = 6, text = "س6 ترتيب", answer = "1-2-3", points = 5)
            )
        )
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun `section 3 correct gives +3 and wrong transfers 3 points with full undo`() = runTest {
        submitSection3(
            dayId = 1,
            questionId = 31,
            answeringTeamId = 1,
            otherTeamId = 2,
            isCorrect = true
        ).getOrThrow()

        assertEquals(3, db.teamDao().getById(1)!!.totalPoints)
        assertEquals(0, db.teamDao().getById(2)!!.totalPoints)

        val wrongAnswerId = submitSection3(
            dayId = 1,
            questionId = 32,
            answeringTeamId = 2,
            otherTeamId = 1,
            isCorrect = false
        ).getOrThrow()

        // Team 2 loses 3, Team 1 gains 3 -> Team 1 = 6, Team 2 = -3
        assertEquals(6, db.teamDao().getById(1)!!.totalPoints)
        assertEquals(-3, db.teamDao().getById(2)!!.totalPoints)
        assertEquals(1, db.transferDao().getByDay(1).size)
        assertEquals(1, db.transferDao().getByRelatedAnswerId(wrongAnswerId).size)

        // Undo reverses the transfer cleanly
        val undoneSection = undoLastAnswer(1).getOrThrow()
        assertEquals(3, undoneSection)
        assertEquals(3, db.teamDao().getById(1)!!.totalPoints)
        assertEquals(0, db.teamDao().getById(2)!!.totalPoints)
        assertTrue(db.transferDao().getByDay(1).isEmpty())
    }

    @Test
    fun `section 4 uses question points on correct and -1 on wrong with undo`() = runTest {
        submitSection4(dayId = 1, questionId = 41, teamId = 1, isCorrect = true).getOrThrow()
        assertEquals(5, db.teamDao().getById(1)!!.totalPoints)

        submitSection4(dayId = 1, questionId = 41, teamId = 2, isCorrect = false).getOrThrow()
        assertEquals(-1, db.teamDao().getById(2)!!.totalPoints)

        undoLastAnswer(1).getOrThrow()
        assertEquals(0, db.teamDao().getById(2)!!.totalPoints)
    }

    @Test
    fun `section 5 awards +1 per correct statement with no penalty on wrong and supports undo`() = runTest {
        val correctCount = submitSection5(
            dayId = 1,
            teamId = 1,
            answers = mapOf(51 to true, 52 to false, 53 to true)
        ).getOrThrow()

        assertEquals(2, correctCount)
        assertEquals(2, db.teamDao().getById(1)!!.totalPoints)
        assertEquals(3, getAnswersForDay(1).first().size)

        // Undo last statement (53 = true -> +1) restores team 1 to 1 point
        val undoneSection = undoLastAnswer(1).getOrThrow()
        assertEquals(5, undoneSection)
        assertEquals(1, db.teamDao().getById(1)!!.totalPoints)
        assertEquals(2, getAnswersForDay(1).first().size)
    }

    @Test
    fun `section 6 awards +6 first correct and +5 second correct and undo reverts both`() = runTest {
        submitSection6(
            dayId = 1,
            questionId = 61,
            firstTeamId = 2,
            firstCorrect = true,
            secondTeamId = 1,
            secondCorrect = true
        ).getOrThrow()

        assertEquals(6, db.teamDao().getById(2)!!.totalPoints)
        assertEquals(5, db.teamDao().getById(1)!!.totalPoints)
        val orders = db.orderSubmissionDao().getByDayAndSection(1, 6)
        assertEquals(2, orders.size)
        assertEquals(1, orders[0].rank)
        assertEquals(2, orders[0].teamId)
        assertEquals(6, orders[0].pointsAwarded)
        assertEquals(2, orders[1].rank)
        assertEquals(1, orders[1].teamId)
        assertEquals(5, orders[1].pointsAwarded)

        // Undo reverts both teams and removes both order_submissions and session_answers rows
        val undoneSection = undoLastAnswer(1).getOrThrow()
        assertEquals(6, undoneSection)
        assertEquals(0, db.teamDao().getById(1)!!.totalPoints)
        assertEquals(0, db.teamDao().getById(2)!!.totalPoints)
        assertTrue(db.orderSubmissionDao().getByDayAndSection(1, 6).isEmpty())
        assertTrue(getAnswersForDay(1).first().isEmpty())
    }

    @Test
    fun `section 4 round exchange deducts 1 from wrong team and awards 1 to answering team with undo`() = runTest {
        submitSection4Round(
            dayId = 1,
            questionId = 41,
            teamId = 1,
            isCorrect = false,
            correctPoints = 1,
            wrongPenalty = -1
        ).getOrThrow()
        assertEquals(-1, db.teamDao().getById(1)!!.totalPoints)

        submitSection4Round(
            dayId = 1,
            questionId = 41,
            teamId = 2,
            isCorrect = true,
            correctPoints = 1,
            wrongPenalty = -1
        ).getOrThrow()
        assertEquals(1, db.teamDao().getById(2)!!.totalPoints)

        undoLastAnswer(1).getOrThrow()
        assertEquals(0, db.teamDao().getById(2)!!.totalPoints)
        assertEquals(-1, db.teamDao().getById(1)!!.totalPoints)
    }

    @Test
    fun `section 6 custom partial scoring supports 0-to-5 plus speed bonus and undo`() = runTest {
        submitSection6Custom(
            dayId = 1,
            questionId = 61,
            firstTeamId = 1,
            firstPoints = 5,
            firstAllCorrectBonus = true,
            secondTeamId = 2,
            secondPoints = 4,
            secondAllCorrectBonus = false
        ).getOrThrow()

        assertEquals(6, db.teamDao().getById(1)!!.totalPoints)
        assertEquals(4, db.teamDao().getById(2)!!.totalPoints)

        val undoneSection = undoLastAnswer(1).getOrThrow()
        assertEquals(6, undoneSection)
        assertEquals(0, db.teamDao().getById(1)!!.totalPoints)
        assertEquals(0, db.teamDao().getById(2)!!.totalPoints)
        assertTrue(db.orderSubmissionDao().getByDayAndSection(1, 6).isEmpty())
    }
}
