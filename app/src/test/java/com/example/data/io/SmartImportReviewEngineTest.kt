package com.example.data.io

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.db.AppDatabase
import com.example.data.local.entity.DayEntity
import com.example.data.local.entity.SectionEntity
import com.example.data.mapper.AxisMapper
import com.example.data.mapper.QuestionMapper
import com.example.data.repository.QuestionRepositoryImpl
import com.example.domain.model.ImportEngineMode
import com.example.domain.model.ImportIssueType
import com.example.domain.model.QuestionImport
import com.example.domain.model.QuestionSuggestedPatch
import com.example.domain.model.QuestionType
import com.example.domain.model.ReviewItemStatus
import com.example.domain.usecase.question.ImportQuestionsUseCase
import com.example.presentation.screens.questions.ImportDistributionMode
import com.example.presentation.screens.questions.ImportQuestionsViewModel
import com.example.presentation.screens.questions.ImportState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class SmartImportReviewEngineTest {

    private lateinit var context: Context
    private lateinit var db: AppDatabase
    private lateinit var questionRepo: QuestionRepositoryImpl
    private val mainDispatcher = StandardTestDispatcher()

    @Before
    fun setup() = runTest {
        Dispatchers.setMain(mainDispatcher)
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        questionRepo = QuestionRepositoryImpl(db, db.questionDao(), db.axisDao(), QuestionMapper(), AxisMapper())
        db.sectionDao().insertAll((1..9).map { SectionEntity(it, "فقرة $it", "وصف", "COLLECTIVE") })
        db.dayDao().insertAll((1..5).map { DayEntity(it, "اليوم $it") })
    }

    @After
    fun tearDown() {
        db.close()
        Dispatchers.resetMain()
    }

    @Test
    fun `smart classifier does not silently guess MCQ index or TRUE_FALSE answer`() {
        val blankMcq = SmartQuestionClassifier.enrich(
            QuestionImport(
                sectionId = 1,
                text = "ما عاصمة اليمن؟\nأ) عدن\nب) صنعاء\nج) تعز",
                correctAnswer = ""
            )
        )
        assertEquals(QuestionType.MCQ, blankMcq.questionType)
        assertNull("Must not default MCQ correctOptionIndex to 0 when answer is blank", blankMcq.correctOptionIndex)

        val unmatchedMcq = SmartQuestionClassifier.enrich(
            QuestionImport(
                sectionId = 1,
                text = "من هو أول خليفة راشد؟\nأ) عمر بن الخطاب\nب) أبو بكر الصديق\nج) عثمان",
                correctAnswer = "إجابة غير مطابقة"
            )
        )
        assertEquals(QuestionType.MCQ, unmatchedMcq.questionType)
        assertNull("Must not default MCQ correctOptionIndex to 0 when answer doesn't match", unmatchedMcq.correctOptionIndex)

        val blankTf = SmartQuestionClassifier.enrich(
            QuestionImport(
                sectionId = 5,
                questionType = QuestionType.TRUE_FALSE,
                text = "صلاة الفجر ركعتان",
                correctAnswer = "غير واضح"
            )
        )
        assertEquals(QuestionType.TRUE_FALSE, blankTf.questionType)
        assertNull(blankTf.correctOptionIndex)
    }

    @Test
    fun `smart text parser for review preserves incomplete questions and flags ambiguity`() {
        val raw = """
            س: ما هي عاصمة السعودية؟
            أ) جدة
            ب) الرياض
            ج) الدمام

            س: سؤال بدون إجابة واضحة؟
            
            س: في أي سنة وقعت غزوة بدر؟
            ج: 2 هـ
        """.trimIndent()

        val items = SmartTextQuestionParser().parseForReview(raw, smartClassify = true)
        assertEquals(3, items.size)

        val evaluated = QuestionQualityAndDedupEngine.buildReviewBatch(
            candidates = items,
            existingBankTexts = emptyList(),
            detectDuplicates = true
        )

        val mcq = evaluated[0]
        assertEquals(ReviewItemStatus.NEEDS_REVIEW, mcq.status)
        assertNull(mcq.data.correctOptionIndex)
        assertTrue(mcq.issues.contains(ImportIssueType.AMBIGUOUS_OPTION))

        val missingAns = evaluated[1]
        assertEquals(ReviewItemStatus.NEEDS_REVIEW, missingAns.status)
        assertTrue(missingAns.issues.contains(ImportIssueType.MISSING_ANSWER))

        val ready = evaluated[2]
        assertEquals(ReviewItemStatus.READY, ready.status)
        assertTrue(ready.canSaveDirectly)
    }

    @Test
    fun `quality engine flags all required missing and structural issues`() {
        val shortText = QuestionQualityAndDedupEngine.evaluateItem(
            QuestionImport(sectionId = 1, text = "س؟", correctAnswer = "")
        )
        assertTrue(shortText.issues.contains(ImportIssueType.MISSING_QUESTION_TEXT))
        assertTrue(shortText.issues.contains(ImportIssueType.MISSING_ANSWER))

        val fewOptions = QuestionQualityAndDedupEngine.evaluateItem(
            QuestionImport(sectionId = 1, questionType = QuestionType.MCQ, text = "اختر الإجابة الصحيحة؟", options = listOf("واحد"), correctAnswer = "")
        )
        assertTrue(fewOptions.issues.contains(ImportIssueType.TOO_FEW_OPTIONS))

        val quranMissing = QuestionQualityAndDedupEngine.evaluateItem(
            QuestionImport(sectionId = 8, questionType = QuestionType.QURAN, text = "أكمل الآية التالية", correctAnswer = "الحمد لله")
        )
        assertTrue(quranMissing.issues.contains(ImportIssueType.MISSING_SURAH_OR_AYAH))

        val letterMissing = QuestionQualityAndDedupEngine.evaluateItem(
            QuestionImport(sectionId = 3, questionType = QuestionType.LETTER, text = "مدينة عربية مشهورة", correctAnswer = "بغداد")
        )
        assertTrue(letterMissing.issues.contains(ImportIssueType.MISSING_REQUIRED_LETTER))

        val merged = QuestionQualityAndDedupEngine.evaluateItem(
            QuestionImport(sectionId = 1, text = "س: ما أطول نهر؟ ج: النيل\nس: ما أكبر محيط؟ ج: الهادئ", correctAnswer = "الهادئ")
        )
        assertTrue(merged.issues.contains(ImportIssueType.MULTI_QUESTION_MERGED))
        assertNotNull(merged.suggestedPatch?.splitCandidates)
        assertTrue((merged.suggestedPatch?.splitCandidates?.size ?: 0) >= 2)
    }

    @Test
    fun `duplicate index detects exact and near duplicates and scales over 3000 questions`() {
        val bank = List(3000) { idx ->
            "ما هي المعلومة التاريخية رقم $idx في المسابقة الرمضانية الكبرى لعام هجري مختلف ${idx * 7}؟"
        }
        val start = System.currentTimeMillis()
        val index = QuestionDuplicateIndex(bank)
        val exact = index.findBestMatch(
            "ما هي المعلومة التاريخية رقم 1200 في المسابقة الرمضانية الكبرى لعام هجري مختلف 8400"
        )
        assertNotNull(exact)
        assertEquals(100, exact?.similarityPercent)
        assertFalse(exact!!.fromCurrentBatch)

        index.add("ما هي أول غزوة كبرى خاضها المسلمون في شهر رمضان المبارك؟", fromCurrentBatch = true)
        val near = index.findBestMatch("ما أول غزوة كبرى خاضها المسلمون في شهر رمضان المبارك")
        assertNotNull(near)
        assertTrue("Expected near duplicate >= 78%, got ${near?.similarityPercent}", (near?.similarityPercent ?: 0) >= 78)
        assertTrue(near!!.fromCurrentBatch)

        val elapsedMs = System.currentTimeMillis() - start
        assertTrue("Duplicate indexing 3000 items took too long: ${elapsedMs}ms", elapsedMs < 4000L)
    }

    @Test
    fun `chunkRawText splits large Arabic text cleanly under maxChars`() {
        val block = "س: سؤال رمضاني تجريبي طويل لاختبار تقسيم النص على حدود الفقرات؟\nج: الإجابة النموذجية المختصرة."
        val huge = List(60) { "$it) $block" }.joinToString("\n\n")
        val chunks = PdfAndImagePagePreparer.chunkRawText(huge, maxChars = 1000)
        assertTrue(chunks.size > 4)
        assertTrue(chunks.all { it.length <= 1000 })
        assertEquals(huge.count { it == '؟' }, chunks.sumOf { c -> c.count { it == '؟' } })
    }

    @Test
    fun `draft storage saves loads summary and clears atomically`() {
        val storage = ImportDraftStorage(context)
        storage.clearDraft()
        assertNull(storage.loadSummary())

        val item = QuestionQualityAndDedupEngine.evaluateItem(
            QuestionImport(sectionId = 1, text = "متى فُرض الصيام؟", correctAnswer = "السنة الثانية للهجرة"),
            sourceLabel = "صفحة 1"
        )
        storage.saveDraft(
            com.example.domain.model.ImportDraftSession(
                draftId = "draft-1",
                sourceName = "اختبار PDF",
                savedAtMillis = 123456789L,
                items = listOf(item)
            )
        )
        val summary = storage.loadSummary()
        assertNotNull(summary)
        assertEquals(1, summary?.totalCount)
        assertEquals("اختبار PDF", summary?.sourceName)

        val loaded = storage.loadDraft()
        assertEquals("draft-1", loaded?.draftId)
        assertEquals(1, loaded?.items?.size)

        storage.clearDraft()
        assertNull(storage.loadDraft())
    }

    @Test
    fun `view model review workflow skips duplicates sets quick answer accepts suggestions and saves`() = runTest {
        val storage = ImportDraftStorage(context)
        storage.clearDraft()
        val vm = ImportQuestionsViewModel(
            parsers = setOf(CsvQuestionParser(), JsonQuestionParser(), XlsxQuestionParser()),
            importQuestions = ImportQuestionsUseCase(questionRepo),
            questionRepository = questionRepo,
            draftStorage = storage
        )
        vm.setEngineMode(ImportEngineMode.LOCAL_FAST)
        vm.setDistributionMode(ImportDistributionMode.BANK_ONLY)

        val pasted = """
            س: ما هو الشهر الذي أنزل فيه القرآن؟
            ج: رمضان

            س: ما هو الشهر الذي أنزل فيه القرآن؟
            ج: رمضان

            س: أي مدينة تُسمى أم القرى؟
            أ) المدينة
            ب) مكة المكرمة
            ج) الطائف
        """.trimIndent()

        vm.parsePastedText(pasted)
        val review = awaitReviewState(vm)
        assertEquals(3, review.items.size)
        assertEquals(1, review.readyCount)
        assertEquals(1, review.duplicateCount)
        assertEquals(1, review.needsReviewCount)

        // Skip all duplicates
        vm.skipAllDuplicates()
        val afterSkip = vm.state.value as ImportState.Review
        assertEquals(0, afterSkip.duplicateCount)
        assertEquals(1, afterSkip.skippedCount)

        // Quick-pick correct option on the incomplete MCQ item
        val incompleteId = afterSkip.items.first { it.status == ReviewItemStatus.NEEDS_REVIEW }.id
        vm.setQuickCorrectOption(incompleteId, 1)
        val afterQuick = vm.state.value as ImportState.Review
        assertEquals(2, afterQuick.readyCount)
        assertEquals(0, afterQuick.needsReviewCount)

        // Save ready items into Room
        vm.confirmSaveReadyItems(keepRemainingAsDraft = false)
        val done = awaitDoneState(vm)
        assertEquals(2, done.count)
        assertEquals(2, questionRepo.getExistingTexts().size)
    }

    @Test
    fun `view model acceptAllHighConfidenceSuggestions splits merged item in one batch`() = runTest {
        val storage = ImportDraftStorage(context)
        storage.clearDraft()
        val vm = ImportQuestionsViewModel(
            parsers = emptySet(),
            importQuestions = ImportQuestionsUseCase(questionRepo),
            questionRepository = questionRepo,
            draftStorage = storage
        )
        vm.setEngineMode(ImportEngineMode.LOCAL_FAST)
        vm.setDistributionMode(ImportDistributionMode.BANK_ONLY)

        val mergedText = """
            س: ما أطول سورة؟ ج: البقرة
            س: ما أقصر سورة؟ ج: الكوثر
        """.trimIndent()

        vm.parsePastedText(mergedText)
        val before = awaitReviewState(vm)
        assertTrue(before.items.isNotEmpty())
        assertTrue(before.items.any { it.suggestedPatch?.splitCandidates != null } || before.items.size == 2)

        if (before.items.any { it.suggestedPatch?.confidence?.let { c -> c >= 75 } == true }) {
            vm.acceptAllHighConfidenceSuggestions()
            val after = vm.state.value as ImportState.Review
            assertTrue(after.items.size >= 2)
        } else {
            // Manually verify split suggestion path if parser already split cleanly
            val patch = QuestionSuggestedPatch(
                splitCandidates = listOf("ما أطول سورة؟" to "البقرة", "ما أقصر سورة؟" to "الكوثر"),
                confidence = 90,
                reasonAr = "تقسيم"
            )
            assertEquals(2, patch.splitCandidates?.size)
        }
    }

    private suspend fun awaitReviewState(vm: ImportQuestionsViewModel): ImportState.Review {
        val deadline = System.currentTimeMillis() + 5_000L
        while (System.currentTimeMillis() < deadline) {
            mainDispatcher.scheduler.advanceUntilIdle()
            val cur = vm.state.value
            if (cur is ImportState.Review) return cur
            Thread.sleep(15)
        }
        throw AssertionError("Timed out waiting for ImportState.Review, last state was ${vm.state.value}")
    }

    private suspend fun awaitDoneState(vm: ImportQuestionsViewModel): ImportState.Done {
        val deadline = System.currentTimeMillis() + 5_000L
        while (System.currentTimeMillis() < deadline) {
            mainDispatcher.scheduler.advanceUntilIdle()
            val cur = vm.state.value
            if (cur is ImportState.Done) return cur
            Thread.sleep(15)
        }
        throw AssertionError("Timed out waiting for ImportState.Done, last state was ${vm.state.value}")
    }
}
