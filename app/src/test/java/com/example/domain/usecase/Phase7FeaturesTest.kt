package com.example.domain.usecase

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.io.DatabaseBackupManager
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
import com.example.data.local.entity.TransferEntity
import com.example.data.preferences.SettingsDataStore
import com.example.data.repository.LeaderboardRepositoryImpl
import com.example.data.repository.SettingsRepositoryImpl
import com.example.domain.model.Contestant
import com.example.domain.model.DayStatus
import com.example.domain.model.ScoreTransaction
import com.example.domain.model.Team
import java.io.File
import java.util.zip.ZipFile
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import android.graphics.Canvas
import android.graphics.pdf.PdfDocument
import java.io.OutputStream
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.Implementation
import org.robolectric.annotation.Implements

@Implements(PdfDocument::class)
class ShadowWorkingPdfDocument {
    private var pagesCount = 0

    @Implementation
    fun __constructor__() {
        // No-op in JVM test shadow
    }

    @Implementation
    fun startPage(pageInfo: PdfDocument.PageInfo): PdfDocument.Page {
        pagesCount++
        val ctor = PdfDocument.Page::class.java.getDeclaredConstructor(
            Canvas::class.java,
            PdfDocument.PageInfo::class.java
        ).apply { isAccessible = true }
        return ctor.newInstance(Canvas(), pageInfo)
    }

    @Implementation
    fun finishPage(page: PdfDocument.Page) {
        // No-op
    }

    @Implementation
    fun writeTo(out: OutputStream) {
        out.write("%PDF-1.4\n% Shadow test PDF ($pagesCount pages)\n%%EOF\n".toByteArray(Charsets.US_ASCII))
    }

    @Implementation
    fun close() {
        // No-op
    }
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], shadows = [ShadowWorkingPdfDocument::class])
class Phase7FeaturesTest {

    private lateinit var context: Context
    private lateinit var db: AppDatabase
    private lateinit var leaderboardRepo: LeaderboardRepositoryImpl
    private lateinit var settingsRepo: SettingsRepositoryImpl

    @Before
    fun setup() = runTest {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()

        leaderboardRepo = LeaderboardRepositoryImpl(
            teamDao = db.teamDao(),
            contestantDao = db.contestantDao(),
            sessionDao = db.sessionAnswerDao(),
            txDao = db.scoreTransactionDao(),
            sectionDao = db.sectionDao()
        )
        settingsRepo = SettingsRepositoryImpl(
            dataStore = SettingsDataStore(context),
            db = db
        )

        db.sectionDao().insertAll(
            (1..9).map { id ->
                SectionEntity(id = id, name = "فقرة $id", description = "وصف $id", type = "axes")
            }
        )
        db.dayDao().insertAll(
            listOf(
                DayEntity(
                    id = 1,
                    title = "اليوم 1",
                    status = DayStatus.COMPLETED.dbValue,
                    currentSection = 9,
                    sessionAxisId = 2
                )
            )
        )
        db.teamDao().insert(TeamEntity(id = 1, name = "الهلال", color = "#0B6E4F", totalPoints = 15))
        db.teamDao().insert(TeamEntity(id = 2, name = "النور", color = "#B8860B", totalPoints = 8))

        db.contestantDao().insert(ContestantEntity(id = 1, name = "أحمد", teamId = 1, totalPoints = 7))
        db.contestantDao().insert(ContestantEntity(id = 2, name = "خالد", teamId = 2, totalPoints = 12))

        db.questionDao().insertAll(
            listOf(
                QuestionEntity(id = 10, sectionId = 1, text = "سؤال 1", answer = "جواب 1", points = 5, isUsed = true),
                QuestionEntity(id = 20, sectionId = 2, text = "سؤال 2", answer = "جواب 2", points = 3, isUsed = true)
            )
        )
    }

    @After
    fun teardown() {
        db.close()
    }

    @Test
    fun `leaderboard and day report aggregate team rankings and section breakdowns`() = runTest {
        db.sessionAnswerDao().insert(
            SessionAnswerEntity(
                dayId = 1,
                sectionId = 1,
                questionId = 10,
                teamId = 1,
                contestantId = null,
                isCorrect = true,
                pointsAwarded = 10
            )
        )
        db.sessionAnswerDao().insert(
            SessionAnswerEntity(
                dayId = 1,
                sectionId = 3,
                questionId = 20,
                teamId = 2,
                contestantId = null,
                isCorrect = true,
                pointsAwarded = 3
            )
        )
        db.scoreTransactionDao().insert(
            ScoreTransactionEntity(
                dayId = 1,
                sectionId = 1,
                teamId = 1,
                contestantId = null,
                delta = 10,
                reason = "إجابة صحيحة"
            )
        )
        db.scoreTransactionDao().insert(
            ScoreTransactionEntity(
                dayId = 1,
                sectionId = 3,
                teamId = 2,
                contestantId = null,
                delta = 3,
                reason = "تخمين صحيح"
            )
        )

        val rankedTeams = leaderboardRepo.observeTeamLeaderboard().first()
        assertEquals(listOf("الهلال", "النور"), rankedTeams.map { it.name })

        val rankedContestants = leaderboardRepo.observeContestantLeaderboard().first()
        assertEquals(listOf("خالد", "أحمد"), rankedContestants.map { it.name })

        val report = leaderboardRepo.observeDayReport(1).first()
        assertEquals(1, report.dayId)
        assertEquals(9, report.sections.size)
        assertEquals(10, report.teams.first { it.team.id == 1 }.dayPoints)
        assertEquals(3, report.teams.first { it.team.id == 2 }.dayPoints)
        assertEquals(10, report.sections.first { it.sectionId == 1 }.teamATotal)
        assertEquals(3, report.sections.first { it.sectionId == 3 }.teamBTotal)
    }

    @Test
    fun `resetSessionData clears session logs and points while keeping teams contestants and questions`() = runTest {
        db.sessionAnswerDao().insert(
            SessionAnswerEntity(
                dayId = 1,
                sectionId = 1,
                questionId = 10,
                teamId = 1,
                contestantId = null,
                isCorrect = true,
                pointsAwarded = 5
            )
        )
        db.scoreTransactionDao().insert(
            ScoreTransactionEntity(
                dayId = 1,
                sectionId = 1,
                teamId = 1,
                contestantId = null,
                delta = 5,
                reason = "نقاط"
            )
        )
        db.transferDao().insert(
            TransferEntity(
                dayId = 1,
                sectionId = 3,
                fromTeamId = 2,
                toTeamId = 1,
                points = 3,
                reason = "تحويل تخمين"
            )
        )

        val result = settingsRepo.resetSessionData()
        assertTrue(result.isSuccess)

        val day = db.dayDao().getById(1)!!
        assertEquals(DayStatus.PENDING.dbValue, day.status)
        assertEquals(1, day.currentSection)
        assertNull(day.sessionAxisId)

        val teams = db.teamDao().observeAll().first()
        assertEquals(2, teams.size)
        assertTrue(teams.all { it.totalPoints == 0 })

        val contestants = db.contestantDao().observeAll().first()
        assertEquals(2, contestants.size)
        assertTrue(contestants.all { it.totalPoints == 0 })

        val q10 = db.questionDao().getById(10)!!
        assertFalse(q10.isUsed)

        assertTrue(db.sessionAnswerDao().observeByDay(1).first().isEmpty())
        assertTrue(db.scoreTransactionDao().getAllOrdered().isEmpty())
    }

    @Test
    fun `excel and pdf exporters write valid report files`() {
        val teams = listOf(
            Team(id = 1, name = "الهلال", color = "#0B6E4F", totalPoints = 25),
            Team(id = 2, name = "النور", color = "#B8860B", totalPoints = 18)
        )
        val contestants = listOf(
            Contestant(id = 1, name = "سارة", teamId = 1, totalPoints = 14)
        )
        val transactions = listOf(
            ScoreTransaction(id = 1, dayId = 1, sectionId = 1, teamId = 1, contestantId = 1, delta = 2, reason = "إجابة صحيحة")
        )

        val xlsx = ExcelExporter(context).export(teams, contestants, transactions)
        assertTrue(xlsx.exists() && xlsx.length() > 0L)

        ZipFile(xlsx).use { zip ->
            assertNotNull(zip.getEntry("[Content_Types].xml"))
            assertNotNull(zip.getEntry("xl/workbook.xml"))
            val sheet1 = zip.getInputStream(zip.getEntry("xl/worksheets/sheet1.xml")).bufferedReader().readText()
            val sheet2 = zip.getInputStream(zip.getEntry("xl/worksheets/sheet2.xml")).bufferedReader().readText()
            val sheet3 = zip.getInputStream(zip.getEntry("xl/worksheets/sheet3.xml")).bufferedReader().readText()
            assertTrue(sheet1.contains("الهلال"))
            assertTrue(sheet2.contains("سارة"))
            assertTrue(sheet3.contains("إجابة صحيحة"))
        }

        val pdf = PdfExporter(context).export(teams, contestants, transactions)
        assertTrue(pdf.exists() && pdf.length() > 0L)
        val header = ByteArray(5)
        pdf.inputStream().use { it.read(header) }
        assertEquals("%PDF-", String(header, Charsets.US_ASCII))
    }

    @Test
    fun `backup manager creates valid sqlite backup and validates restore header`() = runTest {
        val dbName = "ramadan_quiz.db"
        val fileDb = Room.databaseBuilder(context, AppDatabase::class.java, dbName)
            .allowMainThreadQueries()
            .build()
        fileDb.teamDao().insert(TeamEntity(id = 1, name = "الهلال", color = "#0B6E4F", totalPoints = 5))

        val manager = DatabaseBackupManager(context, fileDb)
        val backupFile = manager.backup()
        assertTrue(backupFile.exists() && backupFile.length() >= 16)

        val header = ByteArray(15)
        backupFile.inputStream().use { it.read(header) }
        assertEquals("SQLite format 3", String(header, Charsets.US_ASCII))

        val invalidFile = File(context.cacheDir, "invalid_backup.db").apply {
            writeText("not a sqlite file at all")
        }
        assertFalse(manager.restore(invalidFile))
        assertTrue(manager.restore(backupFile))
        fileDb.close()
    }
}
