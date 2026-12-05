package com.example.presentation

import android.os.Looper
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.db.AppDatabase
import com.example.data.local.entity.DayEntity
import com.example.data.local.entity.SectionEntity
import com.example.data.local.entity.TeamEntity
import com.example.data.mapper.AxisMapper
import com.example.data.mapper.ContestantMapper
import com.example.data.mapper.DayMapper
import com.example.data.mapper.QuestionMapper
import com.example.data.mapper.TeamMapper
import com.example.data.repository.AxisRepositoryImpl
import com.example.data.repository.ContestantRepositoryImpl
import com.example.data.repository.DayRepositoryImpl
import com.example.data.repository.PlannerRepositoryImpl
import com.example.data.repository.QuestionRepositoryImpl
import com.example.data.repository.TeamRepositoryImpl
import com.example.domain.model.DayStatus
import com.example.domain.model.QuestionType
import com.example.domain.usecase.axis.AddAxisUseCase
import com.example.domain.usecase.axis.GetAxesUseCase
import com.example.domain.usecase.contestant.GetContestantsUseCase
import com.example.domain.usecase.question.AddQuestionUseCase
import com.example.domain.usecase.question.GetQuestionUseCase
import com.example.domain.usecase.question.GetQuestionsUseCase
import com.example.domain.usecase.question.UpdateQuestionUseCase
import com.example.domain.usecase.session.GetDaysUseCase
import com.example.domain.usecase.session.GetSectionsUseCase
import com.example.domain.usecase.team.GetTeamsUseCase
import com.example.presentation.screens.days.DayPlannerViewModel
import com.example.presentation.screens.home.HomeViewModel
import com.example.presentation.screens.questions.AddEditQuestionViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.util.concurrent.Executors

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class FlexibleFormAndReadinessTest {

    private lateinit var db: AppDatabase
    private lateinit var questionRepo: QuestionRepositoryImpl
    private lateinit var plannerRepo: PlannerRepositoryImpl
    private lateinit var axisRepo: AxisRepositoryImpl
    private lateinit var dayRepo: DayRepositoryImpl
    private lateinit var teamRepo: TeamRepositoryImpl
    private lateinit var contestantRepo: ContestantRepositoryImpl

    @Before
    fun setup() = runBlocking {
        db = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext(),
            AppDatabase::class.java
        )
            .allowMainThreadQueries()
            .setQueryExecutor(Executors.newSingleThreadExecutor())
            .setTransactionExecutor(Executors.newSingleThreadExecutor())
            .build()

        db.sectionDao().insertAll((1..9).map {
            SectionEntity(id = it, name = "الفقرة $it", description = "وصف $it", type = "COLLECTIVE")
        })
        db.dayDao().insertAll((1..30).map {
            DayEntity(id = it, title = "اليوم $it", status = DayStatus.PENDING.dbValue, currentSection = 1)
        })
        db.teamDao().insert(TeamEntity(id = 1, name = "الفريق أ", color = "#0B6E4F"))
        db.teamDao().insert(TeamEntity(id = 2, name = "الفريق ب", color = "#B8860B"))

        questionRepo = QuestionRepositoryImpl(db, db.questionDao(), db.axisDao(), QuestionMapper(), AxisMapper())
        plannerRepo = PlannerRepositoryImpl(db, db.questionAssignmentDao(), db.questionDao())
        axisRepo = AxisRepositoryImpl(db.axisDao(), AxisMapper())
        dayRepo = DayRepositoryImpl(db.dayDao(), db.sectionDao(), DayMapper())
        teamRepo = TeamRepositoryImpl(db.teamDao(), TeamMapper())
        contestantRepo = ContestantRepositoryImpl(db, db.contestantDao(), db.scoreTransactionDao(), ContestantMapper())
    }

    @After
    fun tearDown() {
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
        assertTrue("Condition timed out", condition())
    }

    @Test
    fun flexibleQuestionForm_supportsDynamicOptionsAndDirectDayAssignment_andUpdatesReadiness() = runBlocking {
        val vm = AddEditQuestionViewModel(
            questionId = null,
            getQuestion = GetQuestionUseCase(questionRepo),
            getAxes = GetAxesUseCase(axisRepo),
            getSections = GetSectionsUseCase(dayRepo),
            addQuestion = AddQuestionUseCase(questionRepo),
            updateQuestion = UpdateQuestionUseCase(questionRepo),
            addAxis = AddAxisUseCase(axisRepo),
            getQuestions = GetQuestionsUseCase(questionRepo),
            plannerRepository = plannerRepo,
            getDays = GetDaysUseCase(dayRepo)
        )

        vm.toggleSectionSelection(2) // select sec 2 as well -> sections 1 & 2
        vm.onQuestionTypeChange(QuestionType.MCQ)
        vm.addMcqOption() // 5 options
        vm.addMcqOption() // 6 options
        assertEquals(6, vm.state.value.options.size)
        vm.removeMcqOption(5) // back to 5 options
        assertEquals(5, vm.state.value.options.size)

        vm.onTextChange("كم عدد ركعات صلاة الفجر؟")
        vm.onOptionChange(0, "ركعتان")
        vm.onOptionChange(1, "ثلاث")
        vm.onOptionChange(2, "أربع")
        vm.onOptionChange(3, "خمس")
        vm.onOptionChange(4, "ست")
        vm.onCorrectOptionIndexChange(0)
        vm.toggleTargetDay(1)
        vm.toggleTargetDay(5)
        vm.onAssignAsReserveChange(true)
        vm.save()

        awaitCondition {
            runBlocking { questionRepo.observeAll().first().isNotEmpty() && plannerRepo.observeAllAssignments().first().isNotEmpty() }
        }

        val savedQuestions = questionRepo.observeAll().first()
        assertTrue(savedQuestions.all { it.options.size == 5 && it.answer == "ركعتان" })

        val scope = CoroutineScope(Dispatchers.Main.immediate)
        try {
            val homeVm = HomeViewModel(
                getTeams = GetTeamsUseCase(teamRepo),
                getContestants = GetContestantsUseCase(contestantRepo),
                getQuestions = GetQuestionsUseCase(questionRepo),
                getDays = GetDaysUseCase(dayRepo),
                getSections = GetSectionsUseCase(dayRepo),
                plannerRepository = plannerRepo
            )
            scope.launch { homeVm.uiState.collect {} }
            awaitCondition { !homeVm.uiState.value.isLoading && homeVm.uiState.value.preparedDaysCount == 2 }
            assertEquals(2, homeVm.uiState.value.preparedDaysCount)

            val plannerVm = DayPlannerViewModel(
                getDays = GetDaysUseCase(dayRepo),
                getSections = GetSectionsUseCase(dayRepo),
                getQuestions = GetQuestionsUseCase(questionRepo),
                plannerRepository = plannerRepo
            )
            scope.launch { plannerVm.state.collect {} }
            awaitCondition { !plannerVm.state.value.isLoading && plannerVm.state.value.assignedDaysByQuestionId.isNotEmpty() }
            val firstQId = savedQuestions.first().id
            assertEquals(listOf(1, 5), plannerVm.state.value.assignedDaysByQuestionId[firstQId])
        } finally {
            scope.cancel()
        }
    }
}
