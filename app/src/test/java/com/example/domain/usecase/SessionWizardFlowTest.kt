package com.example.domain.usecase

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.db.AppDatabase
import com.example.data.local.entity.ContestantEntity
import com.example.data.local.entity.DayEntity
import com.example.data.local.entity.QuestionEntity
import com.example.data.local.entity.SectionEntity
import com.example.data.local.entity.TeamEntity
import com.example.data.mapper.DayMapper
import com.example.data.mapper.ScoreTransactionMapper
import com.example.data.mapper.SessionAnswerMapper
import com.example.data.repository.DayRepositoryImpl
import com.example.data.repository.SessionRepositoryImpl
import com.example.data.scoring.ScoreEngineImpl
import com.example.domain.model.DayStatus
import com.example.domain.model.SectionParticipationMode
import com.example.domain.usecase.session.FinishDayUseCase
import com.example.domain.usecase.session.GetAnswersForDayUseCase
import com.example.domain.usecase.session.GetDayUseCase
import com.example.domain.usecase.session.GetSectionsUseCase
import com.example.domain.usecase.session.ReorderSectionsUseCase
import com.example.domain.usecase.session.ResetSectionsToDefaultUseCase
import com.example.domain.usecase.session.StartDayUseCase
import com.example.domain.usecase.session.SubmitSessionAnswerUseCase
import com.example.domain.usecase.session.UndoLastAnswerUseCase
import com.example.domain.usecase.session.UpdateCurrentSectionUseCase
import com.example.domain.usecase.session.UpdateSectionUseCase
import com.example.domain.usecase.session.UpdateSessionAxisUseCase
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class SessionWizardFlowTest {

    private lateinit var db: AppDatabase
    private lateinit var dayRepository: DayRepositoryImpl
    private lateinit var sessionRepository: SessionRepositoryImpl
    private lateinit var scoreEngine: ScoreEngineImpl

    private lateinit var startDay: StartDayUseCase
    private lateinit var finishDay: FinishDayUseCase
    private lateinit var getDay: GetDayUseCase
    private lateinit var updateCurrentSection: UpdateCurrentSectionUseCase
    private lateinit var updateSessionAxis: UpdateSessionAxisUseCase
    private lateinit var submitSessionAnswer: SubmitSessionAnswerUseCase
    private lateinit var undoLastAnswer: UndoLastAnswerUseCase
    private lateinit var getAnswersForDay: GetAnswersForDayUseCase

    @Before
    fun setup() = runTest {
        db = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext(),
            AppDatabase::class.java
        ).allowMainThreadQueries().build()

        scoreEngine = ScoreEngineImpl(
            db = db,
            scoreDao = db.scoreTransactionDao(),
            teamDao = db.teamDao(),
            contestantDao = db.contestantDao(),
            transferDao = db.transferDao(),
            mapper = ScoreTransactionMapper()
        )
        dayRepository = DayRepositoryImpl(
            dayDao = db.dayDao(),
            sectionDao = db.sectionDao(),
            mapper = DayMapper()
        )
        sessionRepository = SessionRepositoryImpl(
            db = db,
            sessionAnswerDao = db.sessionAnswerDao(),
            orderSubmissionDao = db.orderSubmissionDao(),
            scoreTransactionDao = db.scoreTransactionDao(),
            scoreEngine = scoreEngine,
            mapper = SessionAnswerMapper()
        )

        startDay = StartDayUseCase(dayRepository)
        finishDay = FinishDayUseCase(dayRepository)
        getDay = GetDayUseCase(dayRepository)
        updateCurrentSection = UpdateCurrentSectionUseCase(dayRepository)
        updateSessionAxis = UpdateSessionAxisUseCase(dayRepository)
        submitSessionAnswer = SubmitSessionAnswerUseCase(sessionRepository)
        undoLastAnswer = UndoLastAnswerUseCase(sessionRepository)
        getAnswersForDay = GetAnswersForDayUseCase(sessionRepository)

        db.dayDao().insertAll(listOf(DayEntity(id = 1, title = "اليوم 1", status = "pending")))
        db.sectionDao().insertAll(
            listOf(
                SectionEntity(id = 1, name = "الفقرة 1", description = "جماعي", type = "collective"),
                SectionEntity(id = 2, name = "الفقرة 2", description = "فردي", type = "individual")
            )
        )
        db.teamDao().insert(TeamEntity(id = 1, name = "الفريق الأول", color = "#0B6E4F"))
        db.teamDao().insert(TeamEntity(id = 2, name = "الفريق الثاني", color = "#B8860B"))
        db.contestantDao().insert(
            ContestantEntity(id = 1, name = "أحمد", teamId = 1, displayNumber = 1)
        )
        db.contestantDao().insert(
            ContestantEntity(id = 2, name = "خالد", teamId = 2, displayNumber = 1)
        )
        db.questionDao().insert(
            QuestionEntity(id = 1, sectionId = 1, axisId = 1, text = "سؤال 1", answer = "جواب 1", points = 2)
        )
        db.questionDao().insert(
            QuestionEntity(id = 2, sectionId = 2, axisId = null, text = "سؤال 2", answer = "جواب 2", points = 1)
        )
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun `startDay moves pending day to in_progress and preserves persisted section on resume`() = runTest {
        startDay(1).getOrThrow()
        var day = getDay(1).first()!!
        assertEquals(DayStatus.IN_PROGRESS, day.status)
        assertEquals(1, day.currentSection)

        updateSessionAxis(1, 2).getOrThrow()
        updateCurrentSection(1, 4).getOrThrow()

        // Calling startDay again on an already in-progress day keeps section 4 and axis 2
        startDay(1).getOrThrow()
        day = getDay(1).first()!!
        assertEquals(DayStatus.IN_PROGRESS, day.status)
        assertEquals(4, day.currentSection)
        assertEquals(2, day.sessionAxisId)
    }

    @Test
    fun `submitSessionAnswer creates linked transactions and undoLastAnswer reverses all of them`() = runTest {
        startDay(1).getOrThrow()

        // Section 1 correct answer -> +2 contestant & +2 team
        val answer1Id = submitSessionAnswer(
            dayId = 1,
            sectionId = 1,
            questionId = 1,
            contestantId = 1,
            teamId = 1,
            isCorrect = true
        ).getOrThrow()

        assertEquals(2, db.teamDao().getById(1)!!.totalPoints)
        assertEquals(2, db.contestantDao().getById(1)!!.totalPoints)
        assertEquals(2, db.scoreTransactionDao().getByRelatedAnswerId(answer1Id).size)

        // Section 2 wrong answer for team 2 -> -1 contestant & -1 team
        val answer2Id = submitSessionAnswer(
            dayId = 1,
            sectionId = 2,
            questionId = 2,
            contestantId = 2,
            teamId = 2,
            isCorrect = false
        ).getOrThrow()

        assertEquals(-1, db.teamDao().getById(2)!!.totalPoints)
        assertEquals(-1, db.contestantDao().getById(2)!!.totalPoints)
        assertEquals(2, db.scoreTransactionDao().getByRelatedAnswerId(answer2Id).size)
        assertEquals(2, getAnswersForDay(1).first().size)

        // Undo last answer (answer2Id) -> restores team 2 & contestant 2 to 0, leaves answer1 intact
        val undoneSection = undoLastAnswer(1).getOrThrow()
        assertEquals(2, undoneSection)
        assertEquals(0, db.teamDao().getById(2)!!.totalPoints)
        assertEquals(0, db.contestantDao().getById(2)!!.totalPoints)
        assertTrue(db.scoreTransactionDao().getByRelatedAnswerId(answer2Id).isEmpty())

        val remainingAnswers = getAnswersForDay(1).first()
        assertEquals(1, remainingAnswers.size)
        assertEquals(answer1Id, remainingAnswers.first().id)
        assertEquals(2, db.teamDao().getById(1)!!.totalPoints)
        assertEquals(2, db.contestantDao().getById(1)!!.totalPoints)
    }

    @Test
    fun `undoLastAnswer fails cleanly when no answers exist`() = runTest {
        val result = undoLastAnswer(1)
        assertTrue(result.isFailure)
        assertNull(db.sessionAnswerDao().getLastForDay(1))
    }

    @Test
    fun `finishDay marks day as completed`() = runTest {
        startDay(1).getOrThrow()
        finishDay(1).getOrThrow()

        val day = getDay(1).first()!!
        assertEquals(DayStatus.COMPLETED, day.status)
    }

    @Test
    fun `submitSessionAnswer supports zero penalty for letter questions and undo`() = runTest {
        startDay(1).getOrThrow()
        val answerId = submitSessionAnswer(
            dayId = 1,
            sectionId = 2,
            questionId = 2,
            contestantId = 1,
            teamId = 1,
            isCorrect = false,
            pointsOverride = 1,
            penaltyOverride = 0
        ).getOrThrow()

        assertEquals(0, db.teamDao().getById(1)!!.totalPoints)
        assertEquals(0, db.contestantDao().getById(1)!!.totalPoints)
        assertEquals(1, getAnswersForDay(1).first().count { it.id == answerId })

        val undoneSection = undoLastAnswer(1).getOrThrow()
        assertEquals(2, undoneSection)
        assertTrue(getAnswersForDay(1).first().isEmpty())
    }

    @Test
    fun `reorder update and reset sections persist sorted order and participation modes`() = runTest {
        val getSections = GetSectionsUseCase(dayRepository)
        val reorderSections = ReorderSectionsUseCase(dayRepository)
        val updateSection = UpdateSectionUseCase(dayRepository)
        val resetSections = ResetSectionsToDefaultUseCase(dayRepository)

        reorderSections(listOf(2, 1)).getOrThrow()
        var sections = getSections().first()
        assertEquals(2, sections.first().id)
        assertEquals(1, sections.first().sortOrder)

        // Disable section 2 and verify startDay picks first enabled section (section 1)
        val updatedSec2 = sections.first { it.id == 2 }.copy(
            isEnabled = false,
            participationMode = SectionParticipationMode.COLLECTIVE
        )
        updateSection(updatedSec2).getOrThrow()
        startDay(1).getOrThrow()
        assertEquals(1, getDay(1).first()!!.currentSection)

        // Reset restores Hamza Al-Fuhaidi defaults (all 9 sections)
        resetSections().getOrThrow()
        sections = getSections().first()
        assertEquals(9, sections.size)
        assertEquals(1, sections.first().id)
        assertEquals(SectionParticipationMode.INDIVIDUAL, sections.first { it.id == 2 }.participationMode)
    }
}
