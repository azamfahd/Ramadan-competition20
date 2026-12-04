package com.example.domain.usecase

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.io.CsvQuestionParser
import com.example.data.io.JsonQuestionParser
import com.example.data.local.db.AppDatabase
import com.example.data.local.entity.SectionEntity
import com.example.data.mapper.AxisMapper
import com.example.data.mapper.QuestionMapper
import com.example.data.repository.AxisRepositoryImpl
import com.example.data.repository.QuestionRepositoryImpl
import com.example.domain.model.Question
import com.example.domain.usecase.axis.AddAxisUseCase
import com.example.domain.usecase.axis.GetAxesUseCase
import com.example.domain.usecase.question.AddQuestionUseCase
import com.example.domain.usecase.question.DeleteQuestionUseCase
import com.example.domain.usecase.question.GetQuestionsUseCase
import com.example.domain.usecase.question.ImportQuestionsUseCase
import com.example.domain.usecase.question.UpdateQuestionUseCase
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
class QuestionImportAndCrudTest {

    private lateinit var db: AppDatabase
    private lateinit var questionRepository: QuestionRepositoryImpl
    private lateinit var axisRepository: AxisRepositoryImpl
    private lateinit var addQuestion: AddQuestionUseCase
    private lateinit var updateQuestion: UpdateQuestionUseCase
    private lateinit var deleteQuestion: DeleteQuestionUseCase
    private lateinit var getQuestions: GetQuestionsUseCase
    private lateinit var importQuestions: ImportQuestionsUseCase
    private lateinit var getAxes: GetAxesUseCase
    private lateinit var addAxis: AddAxisUseCase

    private val csvParser = CsvQuestionParser()
    private val jsonParser = JsonQuestionParser()

    @Before
    fun setup() = runTest {
        db = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext(),
            AppDatabase::class.java
        ).allowMainThreadQueries().build()

        // Seed sections required by foreign keys
        val sections = (1..9).map { id ->
            SectionEntity(id = id, name = "فقرة $id", description = "وصف $id", type = "COLLECTIVE")
        }
        db.sectionDao().insertAll(sections)

        questionRepository = QuestionRepositoryImpl(
            db = db,
            questionDao = db.questionDao(),
            axisDao = db.axisDao(),
            mapper = QuestionMapper(),
            axisMapper = AxisMapper()
        )
        axisRepository = AxisRepositoryImpl(db.axisDao(), AxisMapper())
        addQuestion = AddQuestionUseCase(questionRepository)
        updateQuestion = UpdateQuestionUseCase(questionRepository)
        deleteQuestion = DeleteQuestionUseCase(questionRepository)
        getQuestions = GetQuestionsUseCase(questionRepository)
        importQuestions = ImportQuestionsUseCase(questionRepository)
        getAxes = GetAxesUseCase(axisRepository)
        addAxis = AddAxisUseCase(axisRepository)
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun `csvParser parses RFC4180 quoted commas and reports row errors`() {
        val csv = """
            section_id,axis,text,correct_answer,difficulty,points
            1,الفقه,"ما هو, الركن الأول؟",الشهادتان,1,2
            5,,الشمس تشرق من الغرب,خطأ,1,1
            15,الفقه,سؤال خاطئ,جواب,1,2
            2,محور متجاهل,كم عدد أجزاء القرآن؟,30,2,
        """.trimIndent()

        val result = csvParser.parse(csv)
        assertEquals(3, result.valid.size)
        assertEquals(1, result.errors.size)
        assertEquals(4, result.errors[0].rowNumber)

        assertEquals("ما هو, الركن الأول؟", result.valid[0].data.text)
        assertEquals("الفقه", result.valid[0].data.axisName)
        // Non-section-1 questions ignore axis per design rule
        assertNull(result.valid[2].data.axisName)
        assertEquals(1, result.valid[2].data.points)
    }

    @Test
    fun `jsonParser supports camelCase and snake_case fields and rejects invalid section`() {
        val json = """
            [
              {"sectionId": 1, "axis": "العقيدة", "text": "كم أركان الإيمان؟", "correctAnswer": "ستة", "difficulty": 2, "points": 2},
              {"section_id": 6, "text": "رتّب الخلفاء", "correct_answer": "أبو بكر ثم عمر", "points": 5},
              {"sectionId": 0, "text": "خطأ", "correctAnswer": "خطأ"}
            ]
        """.trimIndent()

        val result = jsonParser.parse(json)
        assertEquals(2, result.valid.size)
        assertEquals(1, result.errors.size)
        assertEquals("العقيدة", result.valid[0].data.axisName)
        assertEquals(5, result.valid[1].data.points)
    }

    @Test
    fun `importQuestions inserts atomically and reuses existing axes without duplicates`() = runTest {
        val existingAxisId = addAxis("الفقه", sectionId = 1).getOrThrow().toInt()

        val csv = """
            section_id,axis,text,correct_answer,difficulty,points
            1,الفقه,سؤال فقه 1,إجابة 1,1,2
            1,السيرة,سؤال سيرة 1,إجابة 2,2,2
            1,السيرة,سؤال سيرة 2,إجابة 3,3,2
            5,,سؤال صح وخطأ,صح,1,1
        """.trimIndent()

        val parsed = csvParser.parse(csv)
        val count = importQuestions(parsed.valid.map { it.data }).getOrThrow()

        assertEquals(4, count)
        val allAxes = getAxes().first()
        assertEquals(2, allAxes.size)
        assertTrue(allAxes.any { it.id == existingAxisId && it.name == "الفقه" })
        assertTrue(allAxes.any { it.name == "السيرة" })

        val allQuestions = getQuestions().first()
        assertEquals(4, allQuestions.size)
        assertEquals(3, getQuestions(sectionId = 1).first().size)
        assertEquals(1, getQuestions(sectionId = 5).first().size)
    }

    @Test
    fun `question CRUD validates fields, updates, and deletes`() = runTest {
        assertTrue(addQuestion(Question(sectionId = 1, text = "", answer = "x")).isFailure)
        assertTrue(addQuestion(Question(sectionId = 1, text = "س", answer = "")).isFailure)

        val id = addQuestion(
            Question(sectionId = 3, text = "خمّن عاصمة السعودية", answer = "الرياض", difficulty = 2, points = 3)
        ).getOrThrow().toInt()

        val created = questionRepository.getQuestion(id)!!
        assertEquals(2, created.difficulty)
        assertEquals(3, created.points)

        updateQuestion(created.copy(answer = "مدينة الرياض", difficulty = 3)).getOrThrow()
        val updated = questionRepository.getQuestion(id)!!
        assertEquals("مدينة الرياض", updated.answer)
        assertEquals(3, updated.difficulty)

        deleteQuestion(id).getOrThrow()
        assertNull(questionRepository.getQuestion(id))
    }
}
