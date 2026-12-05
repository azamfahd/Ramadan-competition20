package com.example.data.io

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.db.AppDatabase
import com.example.data.local.entity.DayEntity
import com.example.data.local.entity.QuestionEntity
import com.example.data.local.entity.SectionEntity
import com.example.data.repository.PlannerRepositoryImpl
import com.example.domain.model.QuestionImport
import com.example.domain.model.QuestionType
import com.example.domain.util.ArabicTextNormalizer
import kotlinx.coroutines.flow.first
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
class SmartImportAndPlannerTest {

    private lateinit var context: Context
    private lateinit var db: AppDatabase
    private lateinit var plannerRepo: PlannerRepositoryImpl

    @Before
    fun setup() = runTest {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        plannerRepo = PlannerRepositoryImpl(db, db.questionAssignmentDao(), db.questionDao())

        db.sectionDao().insertAll((1..9).map { SectionEntity(it, "فقرة $it", "وصف", "COLLECTIVE") })
        db.dayDao().insertAll((1..5).map { DayEntity(it, "اليوم $it") })
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun `smart classifier detects mcq options, quran surah and ayah, and true_false`() {
        val mcq = SmartQuestionClassifier.enrich(
            QuestionImport(
                sectionId = 0,
                text = "ما عاصمة اليمن؟\nأ) عدن\nب) صنعاء\nج) تعز\nد) إب",
                correctAnswer = "صنعاء"
            )
        )
        assertEquals(QuestionType.MCQ, mcq.questionType)
        assertEquals(listOf("عدن", "صنعاء", "تعز", "إب"), mcq.options)
        assertEquals(1, mcq.correctOptionIndex)

        val quran = SmartQuestionClassifier.enrich(
            QuestionImport(
                sectionId = 0,
                text = "اذكر الآية في سورة البقرة آية 183",
                correctAnswer = "يا أيها الذين آمنوا كتب عليكم الصيام"
            )
        )
        assertEquals(QuestionType.QURAN, quran.questionType)
        assertEquals(8, quran.sectionId)
        assertEquals("البقرة", quran.surahName)
        assertEquals("183", quran.ayahNumber)

        val tf = SmartQuestionClassifier.enrich(
            QuestionImport(sectionId = 0, text = "ليلة القدر في العشر الأواخر", correctAnswer = "صح")
        )
        assertEquals(QuestionType.TRUE_FALSE, tf.questionType)
        assertEquals(5, tf.sectionId)
    }

    @Test
    fun `xlsx template bytes round-trip through XlsxQuestionParser cleanly`() {
        val bytes = QuestionTemplateExporter(context).buildSampleXlsxBytes()
        val result = XlsxQuestionParser().parseBytes(bytes, smartClassify = true)

        assertTrue("Unexpected errors: ${result.errors}", result.errors.isEmpty())
        assertEquals(3, result.valid.size)
        assertEquals(QuestionType.MCQ, result.valid[1].data.questionType)
        assertEquals(4, result.valid[1].data.options.size)
        assertEquals("البقرة", result.valid[2].data.surahName)
    }

    @Test
    fun `smart text parser parses Q-A blocks and inline options`() {
        val raw = """
            س: في أي شهر أُنزل القرآن الكريم؟
            أ) شوال
            ب) رمضان
            ج) رجب
            ج: رمضان

            س: تقع مكة في الجزيرة العربية
            ج: صح
        """.trimIndent()

        val result = SmartTextQuestionParser().parseSmartText(raw, smartClassify = true)
        assertTrue(result.errors.isEmpty())
        assertEquals(2, result.valid.size)
        assertEquals(QuestionType.MCQ, result.valid[0].data.questionType)
        assertEquals(QuestionType.TRUE_FALSE, result.valid[1].data.questionType)
    }

    @Test
    fun `arabic normalizer detects near duplicates across hamza and diacritics`() {
        assertTrue(
            ArabicTextNormalizer.isNearDuplicate(
                "ما هي أولُ غَزوةٍ في الإسلام؟",
                "ما هي اول غزوة في الاسلام"
            )
        )
        assertFalse(
            ArabicTextNormalizer.isNearDuplicate(
                "ما عاصمة اليمن",
                "كم عدد أركان الإسلام"
            )
        )
    }

    @Test
    fun `planner auto-distributes unassigned questions evenly across target days`() = runTest {
        db.questionDao().insertAll(
            (1..6).map { idx ->
                QuestionEntity(id = idx, sectionId = 1, text = "سؤال $idx", answer = "جواب $idx", points = 2)
            }
        )

        val assigned = plannerRepo.autoDistributeQuestions(
            targetDays = listOf(1, 2, 3),
            questionsPerDay = 2,
            fixedSectionId = null,
            includeReserve = false
        )
        assertEquals(6, assigned)
        assertEquals(2, plannerRepo.observeDayAssignments(1).first().size)
        assertEquals(2, plannerRepo.observeDayAssignments(2).first().size)
        assertEquals(2, plannerRepo.observeDayAssignments(3).first().size)
    }
}
