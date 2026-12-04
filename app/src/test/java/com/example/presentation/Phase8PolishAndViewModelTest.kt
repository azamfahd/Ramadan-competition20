package com.example.presentation

import android.os.Looper
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.db.AppDatabase
import com.example.data.local.entity.DayEntity
import com.example.data.local.entity.QuestionEntity
import com.example.data.local.entity.SectionEntity
import com.example.data.local.entity.TeamEntity
import com.example.data.mapper.AxisMapper
import com.example.data.mapper.ContestantMapper
import com.example.data.mapper.DayMapper
import com.example.data.mapper.QuestionMapper
import com.example.data.mapper.ScoreTransactionMapper
import com.example.data.mapper.SessionAnswerMapper
import com.example.data.mapper.TeamMapper
import com.example.data.repository.AxisRepositoryImpl
import com.example.data.repository.ContestantRepositoryImpl
import com.example.data.repository.DayRepositoryImpl
import com.example.data.repository.QuestionRepositoryImpl
import com.example.data.repository.SessionRepositoryImpl
import com.example.data.repository.TeamRepositoryImpl
import com.example.data.scoring.ScoreEngineImpl
import com.example.domain.model.DayStatus
import com.example.domain.usecase.axis.GetAxesUseCase
import com.example.domain.usecase.contestant.GetContestantsUseCase
import com.example.domain.usecase.question.GetQuestionsUseCase
import com.example.domain.usecase.session.GetAnswersForDayUseCase
import com.example.domain.usecase.session.GetDayUseCase
import com.example.domain.usecase.session.GetDaysUseCase
import com.example.domain.usecase.session.GetSectionsUseCase
import com.example.domain.usecase.session.StartDayUseCase
import com.example.domain.usecase.session.SubmitSection3AnswerUseCase
import com.example.domain.usecase.session.SubmitSection4AnswerUseCase
import com.example.domain.usecase.session.SubmitSection5BatchUseCase
import com.example.domain.usecase.session.SubmitSection6ResultUseCase
import com.example.domain.usecase.session.SubmitSessionAnswerUseCase
import com.example.domain.usecase.session.UndoLastAnswerUseCase
import com.example.domain.usecase.session.UpdateCurrentSectionUseCase
import com.example.domain.usecase.session.UpdateSessionAxisUseCase
import com.example.domain.usecase.team.GetTeamsUseCase
import com.example.presentation.common.components.EmptyState
import com.example.presentation.screens.days.DaysScreen
import com.example.presentation.screens.days.DaysViewModel
import com.example.presentation.screens.session.SessionWizardViewModel
import com.example.presentation.screens.session.WizardEvent
import com.example.presentation.theme.RamadanQuizTheme
import java.util.concurrent.Executors
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class Phase8PolishAndViewModelTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var db: AppDatabase
    private lateinit var store: ViewModelStore

    @Before
    fun setup() = runBlocking {
        store = ViewModelStore()
        db = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext(),
            AppDatabase::class.java
        )
            .allowMainThreadQueries()
            .setQueryExecutor(Executors.newSingleThreadExecutor())
            .setTransactionExecutor(Executors.newSingleThreadExecutor())
            .build()

        db.sectionDao().insertAll(
            listOf(SectionEntity(id = 1, name = "جماعية", description = "محاور", type = "axes"))
        )
        db.teamDao().insert(TeamEntity(id = 1, name = "الفريق الأول", color = "#0B6E4F"))
        db.teamDao().insert(TeamEntity(id = 2, name = "الفريق الثاني", color = "#B8860B"))
        db.dayDao().insertAll(
            listOf(
                DayEntity(id = 1, title = "اليوم 1", status = DayStatus.PENDING.dbValue, currentSection = 1),
                DayEntity(id = 2, title = "اليوم 2", status = DayStatus.IN_PROGRESS.dbValue, currentSection = 4),
                DayEntity(id = 3, title = "اليوم 3", status = DayStatus.COMPLETED.dbValue, currentSection = 9)
            )
        )
    }

    @After
    fun tearDown() {
        store.clear()
        shadowOf(Looper.getMainLooper()).idle()
        db.close()
    }

    private fun awaitCondition(timeoutMs: Long = 5_000, condition: () -> Boolean) {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline) {
            shadowOf(Looper.getMainLooper()).idle()
            if (condition()) return
            Thread.sleep(15)
        }
        assertTrue("Condition timed out after ${timeoutMs}ms", condition())
    }

    private fun createWizardViewModel(key: String, dayId: Int): SessionWizardViewModel {
        val dayRepo = DayRepositoryImpl(db.dayDao(), db.sectionDao(), DayMapper())
        val teamRepo = TeamRepositoryImpl(db.teamDao(), TeamMapper())
        val contestantRepo = ContestantRepositoryImpl(db, db.contestantDao(), db.scoreTransactionDao(), ContestantMapper())
        val axisRepo = AxisRepositoryImpl(db.axisDao(), AxisMapper())
        val questionRepo = QuestionRepositoryImpl(db, db.questionDao(), db.axisDao(), QuestionMapper(), AxisMapper())
        val scoreEngine = ScoreEngineImpl(
            db, db.scoreTransactionDao(), db.teamDao(), db.contestantDao(), db.transferDao(), ScoreTransactionMapper()
        )
        val sessionRepo = SessionRepositoryImpl(
            db, db.sessionAnswerDao(), db.orderSubmissionDao(), db.scoreTransactionDao(),
            scoreEngine, SessionAnswerMapper(), db.questionDao(), db.transferDao()
        )

        val factory = viewModelFactory {
            initializer {
                SessionWizardViewModel(
                    dayId = dayId,
                    getDay = GetDayUseCase(dayRepo),
                    getSections = GetSectionsUseCase(dayRepo),
                    getTeams = GetTeamsUseCase(teamRepo),
                    getContestants = GetContestantsUseCase(contestantRepo),
                    getAxes = GetAxesUseCase(axisRepo),
                    getQuestions = GetQuestionsUseCase(questionRepo),
                    getAnswersForDay = GetAnswersForDayUseCase(sessionRepo),
                    startDay = StartDayUseCase(dayRepo),
                    updateCurrentSection = UpdateCurrentSectionUseCase(dayRepo),
                    updateSessionAxis = UpdateSessionAxisUseCase(dayRepo),
                    submitSessionAnswer = SubmitSessionAnswerUseCase(sessionRepo),
                    submitSection3 = SubmitSection3AnswerUseCase(sessionRepo),
                    submitSection4 = SubmitSection4AnswerUseCase(sessionRepo),
                    submitSection5 = SubmitSection5BatchUseCase(sessionRepo),
                    submitSection6 = SubmitSection6ResultUseCase(sessionRepo),
                    undoLastAnswer = UndoLastAnswerUseCase(sessionRepo)
                )
            }
        }
        return ViewModelProvider(store, factory)[key, SessionWizardViewModel::class.java]
    }

    private fun createDaysViewModel(key: String = "days"): DaysViewModel {
        val dayRepo = DayRepositoryImpl(db.dayDao(), db.sectionDao(), DayMapper())
        val questionRepo = QuestionRepositoryImpl(db, db.questionDao(), db.axisDao(), QuestionMapper(), AxisMapper())
        val factory = viewModelFactory {
            initializer {
                DaysViewModel(
                    getDays = GetDaysUseCase(dayRepo),
                    getQuestions = GetQuestionsUseCase(questionRepo)
                )
            }
        }
        return ViewModelProvider(store, factory)[key, DaysViewModel::class.java]
    }

    @Test
    fun wizardViewModel_resumesInProgressSection_and_warnsOnCompletedDay() {
        val scope = CoroutineScope(Dispatchers.Main.immediate)
        try {
            val resumeVm = createWizardViewModel("resume", dayId = 2)
            scope.launch { resumeVm.state.collect {} }
            awaitCondition { !resumeVm.state.value.isLoading }
            assertEquals(4, resumeVm.state.value.currentSection)

            val completedVm = createWizardViewModel("completed", dayId = 3)
            val receivedEvents = mutableListOf<WizardEvent>()
            scope.launch { completedVm.events.collect { receivedEvents.add(it) } }
            awaitCondition { receivedEvents.isNotEmpty() }
            val event = receivedEvents.first()
            assertTrue(event is WizardEvent.Error)
            assertEquals("هذا اليوم منتهٍ — افتح الملخص", (event as WizardEvent.Error).message)
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun daysViewModel_tracksEmptyAndPopulatedQuestionBank() {
        val scope = CoroutineScope(Dispatchers.Main.immediate)
        try {
            val vm = createDaysViewModel()
            scope.launch { vm.uiState.collect {} }
            awaitCondition { !vm.uiState.value.isLoading }
            assertFalse(vm.uiState.value.hasQuestions)

            runBlocking {
                db.questionDao().insert(
                    QuestionEntity(sectionId = 1, text = "سؤال تجريبي", answer = "جواب", points = 2)
                )
            }
            awaitCondition { vm.uiState.value.hasQuestions }
            assertTrue(vm.uiState.value.hasQuestions)
            assertEquals(1, vm.uiState.value.questionCount)
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun composeEmptyState_invokesSkipAction() {
        var skipped = false
        composeRule.setContent {
            RamadanQuizTheme {
                EmptyState(
                    icon = Icons.Filled.Info,
                    title = "لا توجد أسئلة للفقرة 1",
                    subtitle = "أضف أسئلة أولًا أو تخطَّ الفقرة.",
                    actionText = "تخطي الفقرة",
                    onAction = { skipped = true }
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("لا توجد أسئلة للفقرة 1").assertIsDisplayed()
        composeRule.onNodeWithTag("empty_state_action_button").performClick()
        assertTrue(skipped)
    }

    @Test
    fun composeDaysScreen_blocksPendingDayWithoutQuestions_withSnackbar() {
        val vm = createDaysViewModel("compose_days")
        var navigatedDay: Int? = null

        composeRule.setContent {
            RamadanQuizTheme {
                DaysScreen(
                    onDayClick = { id, _ -> navigatedDay = id },
                    viewModel = vm
                )
            }
        }

        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithTag("day_card_1").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("day_card_1").performClick()

        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithText("أضف أسئلة في بنك الأسئلة أولًا")
                .fetchSemanticsNodes().isNotEmpty()
        }
        assertEquals(null, navigatedDay)
        composeRule.onNodeWithText("أضف أسئلة في بنك الأسئلة أولًا").assertIsDisplayed()
    }
}
