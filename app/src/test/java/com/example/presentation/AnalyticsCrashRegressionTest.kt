package com.example.presentation

import android.os.Looper
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollToNode
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.db.AppDatabase
import com.example.data.local.entity.ContestantEntity
import com.example.data.local.entity.DayEntity
import com.example.data.local.entity.QuestionEntity
import com.example.data.local.entity.SectionEntity
import com.example.data.local.entity.SessionAnswerEntity
import com.example.data.local.entity.TeamEntity
import com.example.data.repository.AnalyticsRepositoryImpl
import com.example.domain.model.DayStatus
import com.example.presentation.screens.results.AnalyticsScreen
import com.example.presentation.screens.results.AnalyticsViewModel
import com.example.presentation.theme.RamadanQuizTheme
import java.util.concurrent.Executors
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class AnalyticsCrashRegressionTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var db: AppDatabase

    @Before
    fun setup() {
        runBlocking {
            db = Room.inMemoryDatabaseBuilder(
                ApplicationProvider.getApplicationContext(),
                AppDatabase::class.java
            )
                .allowMainThreadQueries()
                .setQueryExecutor(Executors.newSingleThreadExecutor())
                .setTransactionExecutor(Executors.newSingleThreadExecutor())
                .build()

            db.sectionDao().insertAll((1..9).map { SectionEntity(it, "فقرة $it", "وصف", "COLLECTIVE") })
            db.dayDao().insertAll(
                listOf(
                    DayEntity(id = 1, title = "اليوم 1", status = DayStatus.COMPLETED.dbValue),
                    DayEntity(id = 2, title = "اليوم 2", status = DayStatus.IN_PROGRESS.dbValue)
                )
            )
            // IDs 1 and 2 intentionally overlap with contestant IDs 1 and 2
            db.teamDao().insert(TeamEntity(id = 1, name = "فريق الهلال", color = "#0B6E4F", totalPoints = 12))
            db.teamDao().insert(TeamEntity(id = 2, name = "فريق النور", color = "#B8860B", totalPoints = 8))

            db.contestantDao().insert(ContestantEntity(id = 1, name = "أحمد", teamId = 1, displayNumber = 1, totalPoints = 7))
            db.contestantDao().insert(ContestantEntity(id = 2, name = "سالم", teamId = 2, displayNumber = 2, totalPoints = 5))
            db.contestantDao().insert(ContestantEntity(id = 3, name = "خالد", teamId = 1, displayNumber = 3, totalPoints = 5))

            db.questionDao().insert(QuestionEntity(id = 1, sectionId = 1, text = "سؤال", answer = "جواب", isUsed = true))
            db.sessionAnswerDao().insert(
                SessionAnswerEntity(dayId = 1, sectionId = 1, questionId = 1, teamId = 1, contestantId = 1, isCorrect = true, pointsAwarded = 7)
            )
            db.sessionAnswerDao().insert(
                SessionAnswerEntity(dayId = 1, sectionId = 2, questionId = 1, teamId = 2, contestantId = 2, isCorrect = true, pointsAwarded = 5)
            )
            db.sessionAnswerDao().insert(
                SessionAnswerEntity(dayId = 2, sectionId = 1, questionId = 1, teamId = 1, contestantId = 3, isCorrect = true, pointsAwarded = 5)
            )
        }
    }

    @After
    fun tearDown() {
        shadowOf(Looper.getMainLooper()).idle()
        db.close()
    }

    @Test
    fun analyticsScreen_rendersTeamsChartsAndContestants_withoutDuplicateKeyCrash() {
        val repo = AnalyticsRepositoryImpl(
            teamDao = db.teamDao(),
            contestantDao = db.contestantDao(),
            dayDao = db.dayDao(),
            sectionDao = db.sectionDao(),
            questionDao = db.questionDao(),
            sessionAnswerDao = db.sessionAnswerDao()
        )
        val viewModel = AnalyticsViewModel(repo)

        composeRule.setContent {
            RamadanQuizTheme {
                AnalyticsScreen(
                    onBackClick = {},
                    onExportClick = {},
                    viewModel = viewModel
                )
            }
        }

        composeRule.waitUntil(5_000) {
            shadowOf(Looper.getMainLooper()).idle()
            composeRule.onAllNodesWithText("فريق الهلال").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithText("فريق الهلال").assertIsDisplayed()
        composeRule.onNodeWithText("فريق النور").assertIsDisplayed()

        composeRule.onNodeWithTag("analytics_list")
            .performScrollToNode(hasText("منحنى التقدم التراكمي عبر الأيام"))
        composeRule.onNodeWithText("منحنى التقدم التراكمي عبر الأيام").assertIsDisplayed()

        composeRule.onNodeWithTag("analytics_list")
            .performScrollToNode(hasText("توزيع النقاط حسب الفقرات (1–9)"))
        composeRule.onNodeWithText("توزيع النقاط حسب الفقرات (1–9)").assertIsDisplayed()

        composeRule.onNodeWithTag("analytics_list")
            .performScrollToNode(hasText("1. أحمد"))
        composeRule.onNodeWithText("1. أحمد").assertIsDisplayed()
    }
}
