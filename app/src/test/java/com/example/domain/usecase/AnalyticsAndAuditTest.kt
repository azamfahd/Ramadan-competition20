package com.example.domain.usecase

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.io.ExcelExporter
import com.example.data.io.PdfExporter
import com.example.data.local.db.AppDatabase
import com.example.data.local.entity.ContestantEntity
import com.example.data.local.entity.DayEntity
import com.example.data.local.entity.QuestionEntity
import com.example.data.local.entity.ScoreTransactionEntity
import com.example.data.local.entity.SectionEntity
import com.example.data.local.entity.SessionAnswerEntity
import com.example.data.local.entity.TeamEntity
import com.example.data.repository.AnalyticsRepositoryImpl
import com.example.data.repository.AuditRepositoryImpl
import com.example.data.repository.ExportRepositoryImpl
import com.example.domain.model.DayStatus
import com.example.domain.model.ExportFormat
import java.io.File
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
class AnalyticsAndAuditTest {

    private lateinit var context: Context
    private lateinit var db: AppDatabase

    @Before
    fun setup() = runTest {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()

        db.sectionDao().insertAll((1..9).map { SectionEntity(it, "فقرة $it", "وصف", "COLLECTIVE") })
        db.dayDao().insertAll(
            listOf(
                DayEntity(id = 1, title = "اليوم 1", status = DayStatus.COMPLETED.dbValue),
                DayEntity(id = 2, title = "اليوم 2", status = DayStatus.PENDING.dbValue)
            )
        )
        db.teamDao().insert(TeamEntity(id = 1, name = "الهلال", color = "#0B6E4F", totalPoints = 10))
        db.teamDao().insert(TeamEntity(id = 2, name = "النور", color = "#B8860B", totalPoints = 4))
        db.contestantDao().insert(ContestantEntity(id = 1, name = "عمر", teamId = 1, totalPoints = 6))
        db.questionDao().insertAll(
            listOf(
                QuestionEntity(id = 1, sectionId = 1, text = "س1", answer = "ج1", isUsed = true)
            )
        )
        db.sessionAnswerDao().insert(
            SessionAnswerEntity(dayId = 1, sectionId = 1, questionId = 1, teamId = 1, contestantId = 1, isCorrect = true, pointsAwarded = 6)
        )
        db.sessionAnswerDao().insert(
            SessionAnswerEntity(dayId = 1, sectionId = 2, questionId = 1, teamId = 2, contestantId = null, isCorrect = true, pointsAwarded = 4)
        )
        db.scoreTransactionDao().insert(
            ScoreTransactionEntity(dayId = 1, sectionId = 1, teamId = 1, contestantId = 1, delta = 6, reason = "نقاط")
        )
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun `analytics repository aggregates day progression, accuracy, and section comparison`() = runTest {
        val repo = AnalyticsRepositoryImpl(
            teamDao = db.teamDao(),
            contestantDao = db.contestantDao(),
            dayDao = db.dayDao(),
            sectionDao = db.sectionDao(),
            questionDao = db.questionDao(),
            sessionAnswerDao = db.sessionAnswerDao()
        )
        val summary = repo.observeAnalytics().first()
        assertEquals(1, summary.completedDays)
        assertEquals(2, summary.totalAnswers)
        assertEquals(100, summary.teamAnalytics[0].accuracyPercent)
        assertEquals(1, summary.dayProgression.size)
        assertEquals(6, summary.dayProgression[0].teamACumulative)
        assertEquals(4, summary.dayProgression[0].teamBCumulative)
        assertEquals(9, summary.sectionComparisons.size)
        assertEquals(6, summary.sectionComparisons.first { it.sectionId == 1 }.teamATotal)
    }

    @Test
    fun `audit repository records and clears audit logs`() = runTest {
        val auditRepo = AuditRepositoryImpl(db.auditLogDao())
        auditRepo.log("ADD_QUESTION", "question", "1", "تمت إضافة سؤال")
        auditRepo.log("EXPORT", "report", "CSV", "تم التصدير")

        val logs = auditRepo.observeRecent(10).first()
        assertEquals(2, logs.size)

        auditRepo.clearAll()
        assertTrue(auditRepo.observeRecent(10).first().isEmpty())
    }

    @Test
    fun `export repository writes valid CSV and JSON reports`() = runTest {
        val exportRepo = ExportRepositoryImpl(
            context = context,
            teamDao = db.teamDao(),
            contestantDao = db.contestantDao(),
            scoreTransactionDao = db.scoreTransactionDao(),
            pdfExporter = PdfExporter(context),
            excelExporter = ExcelExporter(context)
        )

        val csvRes = exportRepo.exportFullReport(ExportFormat.CSV)
        assertTrue(csvRes.isSuccess)
        val exportsDir = File(context.cacheDir, "exports")
        assertTrue(exportsDir.listFiles()?.any { it.extension == "csv" && it.readText().contains("الهلال") } == true)

        val jsonRes = exportRepo.exportFullReport(ExportFormat.JSON)
        assertTrue(jsonRes.isSuccess)
        assertTrue(exportsDir.listFiles()?.any { it.extension == "json" && it.readText().contains("\"teams\"") } == true)
    }
}
