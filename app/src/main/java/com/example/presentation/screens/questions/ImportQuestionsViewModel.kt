package com.example.presentation.screens.questions

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ai.GeminiQuestionExtractor
import com.example.data.io.CsvQuestionParser
import com.example.data.io.ImportDraftStorage
import com.example.data.io.JsonQuestionParser
import com.example.data.io.PdfAndImagePagePreparer
import com.example.data.io.QuestionParser
import com.example.data.io.QuestionQualityAndDedupEngine
import com.example.data.io.QuestionTemplateExporter
import com.example.data.io.SmartQuestionClassifier
import com.example.data.io.SmartTextQuestionParser
import com.example.data.io.XlsxQuestionParser
import com.example.domain.model.BatchProgress
import com.example.domain.model.FailedImportUnit
import com.example.domain.model.ImportDraftSession
import com.example.domain.model.ImportEngineMode
import com.example.domain.model.QuestionAssignment
import com.example.domain.model.QuestionImport
import com.example.domain.model.QuestionReviewItem
import com.example.domain.model.QuestionType
import com.example.domain.model.ReviewFilterTab
import com.example.domain.model.ReviewItemStatus
import com.example.domain.model.ReviewOriginEngine
import com.example.domain.model.SavedDraftSummary
import com.example.domain.repository.AuditRepository
import com.example.domain.repository.PlannerRepository
import com.example.domain.repository.QuestionRepository
import com.example.domain.usecase.question.ImportQuestionsUseCase
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID

private const val TAG = "ImportQuestionsVM"
private const val SAVE_CHUNK_SIZE = 200
private const val AI_REPAIR_CHUNK_SIZE = 10

enum class ImportDistributionMode(val labelAr: String) {
    BANK_ONLY("حفظ في بنك الأسئلة فقط"),
    SMART_ALL_DAYS("توزيع ذكي على كل الأيام (1–30)"),
    SPECIFIC_DAYS("تخصيص لأيام محددة")
}

data class ImportConfig(
    val engineMode: ImportEngineMode = ImportEngineMode.HYBRID_SMART,
    val smartClassify: Boolean = true,
    val skipDuplicates: Boolean = true,
    val distributionMode: ImportDistributionMode = ImportDistributionMode.SMART_ALL_DAYS,
    val questionsPerDay: Int = 5,
    val selectedDays: Set<Int> = setOf(1, 2, 3),
    val fixedSectionId: Int? = null
)

sealed interface ImportState {
    data class Idle(val savedDraft: SavedDraftSummary? = null) : ImportState

    data class Processing(val progress: BatchProgress) : ImportState

    data class Review(
        val sourceName: String,
        val items: List<QuestionReviewItem>,
        val failedUnits: List<FailedImportUnit> = emptyList(),
        val activeFilter: ReviewFilterTab = ReviewFilterTab.ALL,
        val searchQuery: String = "",
        val isAiRepairing: Boolean = false,
        val aiErrorMessage: String? = null
    ) : ImportState {
        val readyCount: Int get() = items.count { it.canSaveDirectly }
        val needsReviewCount: Int get() = items.count { it.status == ReviewItemStatus.NEEDS_REVIEW }
        val duplicateCount: Int get() = items.count { it.status == ReviewItemStatus.DUPLICATE }
        val suggestionCount: Int get() = items.count { it.suggestedPatch != null && !it.isUserSkipped }
        val skippedCount: Int get() = items.count { it.status == ReviewItemStatus.SKIPPED }
    }

    data class Importing(val doneCount: Int, val totalCount: Int) : ImportState

    data class Done(val count: Int, val assignedCount: Int = 0, val remainingDraftCount: Int = 0) : ImportState

    data class Failed(val message: String, val canResumeDraft: Boolean = false) : ImportState
}

sealed interface ImportEvent {
    data class Message(val text: String) : ImportEvent
    data class ShareTemplate(val uriString: String, val mimeType: String) : ImportEvent
}

class ImportQuestionsViewModel(
    parsers: Set<QuestionParser>,
    private val importQuestions: ImportQuestionsUseCase,
    private val questionRepository: QuestionRepository? = null,
    private val plannerRepository: PlannerRepository? = null,
    private val auditRepository: AuditRepository? = null,
    private val templateExporter: QuestionTemplateExporter? = null,
    private val draftStorage: ImportDraftStorage? = null,
    private val geminiExtractor: GeminiQuestionExtractor? = null
) : ViewModel() {

    private val parserByExt: Map<String, QuestionParser> =
        parsers.flatMap { p -> p.supportedExtensions.map { it.lowercase() to p } }.toMap()

    private val _config = MutableStateFlow(ImportConfig())
    val config: StateFlow<ImportConfig> = _config.asStateFlow()

    private val _state = MutableStateFlow<ImportState>(ImportState.Idle())
    val state: StateFlow<ImportState> = _state.asStateFlow()

    private val _events = Channel<ImportEvent>(Channel.BUFFERED)
    val events = _events.receiveAsFlow()

    private var activeBatchJob: Job? = null
    @Volatile
    private var isBatchPaused: Boolean = false
    private var cachedExistingBankTexts: List<String> = emptyList()
    private var activeDraftId: String = UUID.randomUUID().toString()

    init {
        refreshDraftSummary()
    }

    private fun refreshDraftSummary() {
        val storage = draftStorage ?: return
        viewModelScope.launch {
            val summary = withContext(Dispatchers.IO) { storage.loadSummary() }
            if (_state.value is ImportState.Idle) {
                _state.value = ImportState.Idle(savedDraft = summary)
            }
        }
    }

    fun setEngineMode(mode: ImportEngineMode) = _config.update { it.copy(engineMode = mode) }
    fun setSmartClassify(enabled: Boolean) = _config.update { it.copy(smartClassify = enabled) }
    fun setSkipDuplicates(enabled: Boolean) = _config.update { it.copy(skipDuplicates = enabled) }
    fun setDistributionMode(mode: ImportDistributionMode) = _config.update { it.copy(distributionMode = mode) }
    fun setQuestionsPerDay(count: Int) = _config.update { it.copy(questionsPerDay = count.coerceIn(1, 30)) }
    fun setFixedSectionId(sectionId: Int?) = _config.update { it.copy(fixedSectionId = sectionId) }

    fun toggleSelectedDay(dayId: Int) = _config.update { cfg ->
        val next = if (dayId in cfg.selectedDays) {
            if (cfg.selectedDays.size > 1) cfg.selectedDays - dayId else cfg.selectedDays
        } else cfg.selectedDays + dayId
        cfg.copy(selectedDays = next)
    }

    fun selectDayRange(days: Iterable<Int>) = _config.update {
        val set = days.filter { d -> d in 1..30 }.toSet()
        it.copy(selectedDays = if (set.isEmpty()) setOf(1) else set)
    }

    fun parseBytes(fileName: String, bytes: ByteArray) {
        val ext = fileName.substringAfterLast('.', "").lowercase()
        val cfg = _config.value

        if (ext == "txt" && cfg.engineMode == ImportEngineMode.GEMINI_FULL) {
            parsePastedText(bytes.decodeToString(), sourceLabel = fileName)
            return
        }

        viewModelScope.launch {
            _state.value = ImportState.Processing(
                BatchProgress(sourceName = fileName, totalUnits = 1, statusMessage = "جارٍ تحليل الملف...")
            )
            try {
                val rawItems = withContext(Dispatchers.Default) {
                    when (ext) {
                        "xlsx" -> {
                            val xlsx = (parserByExt["xlsx"] as? XlsxQuestionParser) ?: XlsxQuestionParser()
                            xlsx.parseBytesForReview(bytes, smartClassify = cfg.smartClassify)
                        }
                        "csv" -> {
                            val csv = (parserByExt["csv"] as? CsvQuestionParser) ?: CsvQuestionParser()
                            csv.parseForReview(bytes.decodeToString(), smartClassify = cfg.smartClassify)
                        }
                        "json" -> {
                            val json = (parserByExt["json"] as? JsonQuestionParser) ?: JsonQuestionParser()
                            json.parseForReview(bytes.decodeToString(), smartClassify = cfg.smartClassify)
                        }
                        "txt" -> {
                            SmartTextQuestionParser().parseForReview(bytes.decodeToString(), smartClassify = cfg.smartClassify)
                        }
                        else -> throw IllegalArgumentException(
                            "صيغة غير مدعومة: .$ext (المدعوم: PDF، صور، XLSX، CSV، JSON، TXT)"
                        )
                    }
                }
                enterReviewState(fileName, rawItems, emptyList())
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "File parsing failed", e)
                _state.value = ImportState.Failed(e.message ?: "تعذر قراءة الملف")
            }
        }
    }

    fun parsePastedText(rawText: String, sourceLabel: String = "نص مُلصق") {
        val trimmed = rawText.trim()
        if (trimmed.isEmpty()) {
            viewModelScope.launch { _events.send(ImportEvent.Message("النص فارغ. الصق الأسئلة أولاً.")) }
            return
        }
        val cfg = _config.value
        val useGemini = cfg.engineMode == ImportEngineMode.GEMINI_FULL

        if (!useGemini) {
            viewModelScope.launch {
                _state.value = ImportState.Processing(
                    BatchProgress(sourceName = sourceLabel, totalUnits = 1, statusMessage = "جارٍ التحليل المحلي السريع...")
                )
                val items = withContext(Dispatchers.Default) {
                    SmartTextQuestionParser().parseForReview(trimmed, smartClassify = cfg.smartClassify)
                }
                enterReviewState(sourceLabel, items, emptyList())
            }
            return
        }

        val extractor = geminiExtractor
        if (extractor == null) {
            _state.value = ImportState.Failed("محرك Gemini غير مهيأ حالياً. اختر الوضع المحلي أو الهجين.")
            return
        }

        val chunks = PdfAndImagePagePreparer.chunkRawText(trimmed, maxChars = 2200)
        runChunkedBatch(sourceName = sourceLabel, totalUnits = chunks.size) { onUnitDone, onUnitFailed ->
            val collected = mutableListOf<QuestionReviewItem>()
            chunks.forEachIndexed { idx, chunk ->
                waitWhilePaused()
                val label = "دفعة نص ${idx + 1}/${chunks.size}"
                try {
                    val extracted = extractor.extractFromTextChunk(
                        textChunk = chunk,
                        sourceLabel = label,
                        fixedSectionId = cfg.fixedSectionId
                    )
                    collected += extracted
                    onUnitDone(idx + 1, collected.size, "تم استخراج ${collected.size} سؤالاً...")
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Log.e(TAG, "Text chunk $idx failed", e)
                    onUnitFailed(
                        FailedImportUnit(
                            label = label,
                            reason = GeminiQuestionExtractor.describeAiErrorArabic(e),
                            kind = "TEXT_CHUNK",
                            rawTextChunk = chunk
                        )
                    )
                }
            }
            collected
        }
    }

    fun parsePdfPages(
        context: Context,
        fileName: String,
        cachedPdfUri: Uri,
        startPageOneBased: Int,
        endPageOneBased: Int
    ) {
        val extractor = geminiExtractor ?: run {
            _state.value = ImportState.Failed("تحليل صفحات PDF يتطلب محرك Gemini السحابي الاختياري.")
            return
        }
        val cfg = _config.value
        val startIdx = (startPageOneBased - 1).coerceAtLeast(0)
        val endIdx = (endPageOneBased - 1).coerceAtLeast(startIdx)
        val total = (endIdx - startIdx + 1)

        runChunkedBatch(sourceName = fileName, totalUnits = total) { onUnitDone, onUnitFailed ->
            val collected = mutableListOf<QuestionReviewItem>()
            var processed = 0
            for (pageIdx in startIdx..endIdx) {
                waitWhilePaused()
                val pageNum = pageIdx + 1
                val label = "صفحة PDF رقم $pageNum"
                try {
                    val bmp = withContext(Dispatchers.IO) {
                        PdfAndImagePagePreparer.renderPdfPage(context, cachedPdfUri, pageIdx)
                    }
                    try {
                        val extracted = extractor.extractFromImage(
                            bitmap = bmp,
                            sourceLabel = label,
                            fixedSectionId = cfg.fixedSectionId
                        )
                        collected += extracted
                    } finally {
                        bmp.recycle()
                    }
                    processed++
                    onUnitDone(processed, collected.size, "تم تحليل $label — الإجمالي: ${collected.size} سؤالاً")
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    processed++
                    Log.e(TAG, "PDF page $pageNum failed", e)
                    onUnitFailed(
                        FailedImportUnit(
                            label = label,
                            reason = GeminiQuestionExtractor.describeAiErrorArabic(e),
                            kind = "PDF_PAGE",
                            pageNumber = pageNum,
                            uriString = cachedPdfUri.toString()
                        )
                    )
                }
            }
            collected
        }
    }

    fun parseImageUris(context: Context, sourceName: String, uris: List<Uri>) {
        if (uris.isEmpty()) return
        val extractor = geminiExtractor ?: run {
            _state.value = ImportState.Failed("قراءة الصور وخط اليد تتطلب محرك Gemini السحابي الاختياري.")
            return
        }
        val cfg = _config.value

        runChunkedBatch(sourceName = sourceName, totalUnits = uris.size) { onUnitDone, onUnitFailed ->
            val collected = mutableListOf<QuestionReviewItem>()
            uris.forEachIndexed { idx, uri ->
                waitWhilePaused()
                val label = "صورة ${idx + 1}/${uris.size}"
                try {
                    val bmp = withContext(Dispatchers.IO) {
                        PdfAndImagePagePreparer.decodeImageBitmap(context, uri)
                    }
                    try {
                        val extracted = extractor.extractFromImage(
                            bitmap = bmp,
                            sourceLabel = label,
                            fixedSectionId = cfg.fixedSectionId
                        )
                        collected += extracted
                    } finally {
                        bmp.recycle()
                    }
                    onUnitDone(idx + 1, collected.size, "تم تحليل $label — الإجمالي: ${collected.size} سؤالاً")
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Log.e(TAG, "Image $idx failed", e)
                    onUnitFailed(
                        FailedImportUnit(
                            label = label,
                            reason = GeminiQuestionExtractor.describeAiErrorArabic(e),
                            kind = "IMAGE",
                            uriString = uri.toString()
                        )
                    )
                }
            }
            collected
        }
    }

    private fun runChunkedBatch(
        sourceName: String,
        totalUnits: Int,
        work: suspend (
            onUnitDone: (processed: Int, extracted: Int, msg: String) -> Unit,
            onUnitFailed: (FailedImportUnit) -> Unit
        ) -> List<QuestionReviewItem>
    ) {
        activeBatchJob?.cancel()
        isBatchPaused = false
        val failed = mutableListOf<FailedImportUnit>()
        activeBatchJob = viewModelScope.launch {
            _state.value = ImportState.Processing(
                BatchProgress(
                    sourceName = sourceName,
                    totalUnits = totalUnits,
                    statusMessage = "جارٍ بدء التحليل الذكي..."
                )
            )
            try {
                val collected = work(
                    { processed, extracted, msg ->
                        _state.value = ImportState.Processing(
                            BatchProgress(
                                sourceName = sourceName,
                                totalUnits = totalUnits,
                                processedUnits = processed,
                                extractedCount = extracted,
                                failedUnits = failed.size,
                                isPaused = isBatchPaused,
                                statusMessage = msg
                            )
                        )
                    },
                    { unit ->
                        failed += unit
                        val prev = (_state.value as? ImportState.Processing)?.progress ?: BatchProgress(sourceName, totalUnits)
                        _state.value = ImportState.Processing(
                            prev.copy(failedUnits = failed.size, statusMessage = "تعذّرت ${unit.label} — جارٍ متابعة البقية...")
                        )
                    }
                )
                if (collected.isEmpty() && failed.isNotEmpty()) {
                    _state.value = ImportState.Failed(failed.first().reason)
                } else {
                    enterReviewState(sourceName, collected, failed)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Batch processing failed", e)
                _state.value = ImportState.Failed(GeminiQuestionExtractor.describeAiErrorArabic(e))
            }
        }
    }

    fun retryFailedUnits(context: Context) {
        val review = _state.value as? ImportState.Review ?: return
        val extractor = geminiExtractor ?: return
        val toRetry = review.failedUnits
        if (toRetry.isEmpty()) return
        val cfg = _config.value

        runChunkedBatch(sourceName = "${review.sourceName} (إعادة محاولة)", totalUnits = toRetry.size) { onUnitDone, onUnitFailed ->
            val added = mutableListOf<QuestionReviewItem>()
            toRetry.forEachIndexed { idx, unit ->
                waitWhilePaused()
                try {
                    val extracted = when (unit.kind) {
                        "TEXT_CHUNK" -> extractor.extractFromTextChunk(
                            textChunk = unit.rawTextChunk.orEmpty(),
                            sourceLabel = unit.label,
                            fixedSectionId = cfg.fixedSectionId
                        )
                        "PDF_PAGE" -> {
                            val bmp = withContext(Dispatchers.IO) {
                                PdfAndImagePagePreparer.renderPdfPage(
                                    context,
                                    Uri.parse(unit.uriString),
                                    (unit.pageNumber ?: 1) - 1
                                )
                            }
                            try {
                                extractor.extractFromImage(bmp, unit.label, cfg.fixedSectionId)
                            } finally {
                                bmp.recycle()
                            }
                        }
                        "IMAGE" -> {
                            val bmp = withContext(Dispatchers.IO) {
                                PdfAndImagePagePreparer.decodeImageBitmap(context, Uri.parse(unit.uriString))
                            }
                            try {
                                extractor.extractFromImage(bmp, unit.label, cfg.fixedSectionId)
                            } finally {
                                bmp.recycle()
                            }
                        }
                        else -> emptyList()
                    }
                    added += extracted
                    onUnitDone(idx + 1, added.size, "أُعيدت ${unit.label} بنجاح")
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    onUnitFailed(unit.copy(reason = GeminiQuestionExtractor.describeAiErrorArabic(e)))
                }
            }
            review.items + added
        }
    }

    fun togglePauseBatch() {
        isBatchPaused = !isBatchPaused
        val current = _state.value as? ImportState.Processing ?: return
        _state.value = current.copy(
            progress = current.progress.copy(
                isPaused = isBatchPaused,
                statusMessage = if (isBatchPaused) "تم الإيقاف المؤقت — اضغط استئناف للمتابعة" else "جارٍ استئناف التحليل..."
            )
        )
    }

    fun cancelBatch() {
        activeBatchJob?.cancel()
        activeBatchJob = null
        isBatchPaused = false
        _state.value = ImportState.Idle()
        refreshDraftSummary()
    }

    private suspend fun waitWhilePaused() {
        while (isBatchPaused) {
            delay(250)
        }
    }

    private suspend fun enterReviewState(
        sourceName: String,
        rawItems: List<QuestionReviewItem>,
        failedUnits: List<FailedImportUnit>
    ) {
        val cfg = _config.value
        val existingTexts = withContext(Dispatchers.IO) {
            runCatching { questionRepository?.getExistingTexts().orEmpty() }.getOrDefault(emptyList())
        }
        cachedExistingBankTexts = existingTexts
        activeDraftId = UUID.randomUUID().toString()

        val prepared = withContext(Dispatchers.Default) {
            val fixed = cfg.fixedSectionId
            val adjusted = if (fixed != null && fixed in 1..9) {
                rawItems.map { item ->
                    item.copy(
                        data = SmartQuestionClassifier.enrich(
                            raw = item.data.copy(sectionId = fixed),
                            allowInferSection = false,
                            smartClassify = cfg.smartClassify
                        ),
                        sectionUncertainFlag = false
                    )
                }
            } else {
                rawItems
            }
            QuestionQualityAndDedupEngine.buildReviewBatch(
                candidates = adjusted,
                existingBankTexts = existingTexts,
                detectDuplicates = cfg.skipDuplicates
            )
        }

        val review = ImportState.Review(
            sourceName = sourceName,
            items = prepared,
            failedUnits = failedUnits
        )
        _state.value = review
        persistDraftAsync(review)
    }

    fun resumeSavedDraft() {
        val storage = draftStorage ?: return
        viewModelScope.launch {
            val draft = withContext(Dispatchers.IO) { storage.loadDraft() }
            if (draft == null) {
                _events.send(ImportEvent.Message("لا توجد مسودة محفوظة حالياً."))
                return@launch
            }
            activeDraftId = draft.draftId
            cachedExistingBankTexts = withContext(Dispatchers.IO) {
                runCatching { questionRepository?.getExistingTexts().orEmpty() }.getOrDefault(emptyList())
            }
            _state.value = ImportState.Review(
                sourceName = draft.sourceName,
                items = draft.items,
                failedUnits = draft.failedUnits
            )
        }
    }

    fun discardSavedDraft() {
        val storage = draftStorage ?: return
        viewModelScope.launch {
            withContext(Dispatchers.IO) { storage.clearDraft() }
            _state.value = ImportState.Idle(savedDraft = null)
        }
    }

    fun setReviewFilter(tab: ReviewFilterTab) {
        val cur = _state.value as? ImportState.Review ?: return
        _state.value = cur.copy(activeFilter = tab)
    }

    fun setReviewSearchQuery(query: String) {
        val cur = _state.value as? ImportState.Review ?: return
        _state.value = cur.copy(searchQuery = query)
    }

    fun skipAllDuplicates() {
        mutateReviewItems { items ->
            items.map { item ->
                if (item.status == ReviewItemStatus.DUPLICATE) {
                    item.copy(isUserSkipped = true, isManuallyKeptDuplicate = false, status = ReviewItemStatus.SKIPPED)
                } else item
            }
        }
    }

    fun keepDuplicate(itemId: String) {
        mutateReviewItems { items ->
            items.map { item ->
                if (item.id == itemId) {
                    QuestionQualityAndDedupEngine.evaluateItem(
                        raw = item.data,
                        sourceLabel = item.sourceLabel,
                        originEngine = item.originEngine,
                        existingId = item.id,
                        duplicateMatch = item.duplicateMatch,
                        lowOcrFlag = item.lowOcrFlag,
                        sectionUncertainFlag = item.sectionUncertainFlag,
                        existingPatch = item.suggestedPatch,
                        isManuallyKeptDuplicate = true,
                        isUserSkipped = false
                    )
                } else item
            }
        }
    }

    fun toggleSkipItem(itemId: String) {
        mutateReviewItems { items ->
            items.map { item ->
                if (item.id == itemId) {
                    val nextSkip = !item.isUserSkipped
                    QuestionQualityAndDedupEngine.evaluateItem(
                        raw = item.data,
                        sourceLabel = item.sourceLabel,
                        originEngine = item.originEngine,
                        existingId = item.id,
                        duplicateMatch = item.duplicateMatch,
                        lowOcrFlag = item.lowOcrFlag,
                        sectionUncertainFlag = item.sectionUncertainFlag,
                        existingPatch = item.suggestedPatch,
                        isManuallyKeptDuplicate = item.isManuallyKeptDuplicate,
                        isUserSkipped = nextSkip
                    )
                } else item
            }
        }
    }

    fun setQuickCorrectOption(itemId: String, optionIndex: Int) {
        mutateReviewItems { items ->
            items.map { item ->
                if (item.id == itemId && optionIndex in item.data.options.indices) {
                    val chosenAnswer = item.data.options[optionIndex]
                    QuestionQualityAndDedupEngine.evaluateItem(
                        raw = item.data.copy(correctOptionIndex = optionIndex, correctAnswer = chosenAnswer),
                        sourceLabel = item.sourceLabel,
                        originEngine = item.originEngine,
                        existingId = item.id,
                        duplicateMatch = item.duplicateMatch,
                        lowOcrFlag = false,
                        sectionUncertainFlag = item.sectionUncertainFlag,
                        isManuallyKeptDuplicate = item.isManuallyKeptDuplicate,
                        isUserSkipped = false
                    )
                } else item
            }
        }
    }

    fun applySuggestion(itemId: String) {
        mutateReviewItems { items ->
            items.flatMap { item ->
                if (item.id != itemId) listOf(item) else applyPatchToItem(item)
            }
        }
    }

    fun dismissSuggestion(itemId: String) {
        mutateReviewItems { items ->
            items.map { if (it.id == itemId) it.copy(suggestedPatch = null) else it }
        }
    }

    fun acceptAllHighConfidenceSuggestions() {
        mutateReviewItems { items ->
            items.flatMap { item ->
                if ((item.suggestedPatch?.confidence ?: 0) >= 75 && !item.isUserSkipped) {
                    applyPatchToItem(item)
                } else {
                    listOf(item)
                }
            }
        }
    }

    private fun applyPatchToItem(item: QuestionReviewItem): List<QuestionReviewItem> {
        val patch = item.suggestedPatch ?: return listOf(item)
        val splits = patch.splitCandidates
        return if (!splits.isNullOrEmpty() && splits.size >= 2) {
            splits.mapIndexed { idx, (q, a) ->
                val enriched = SmartQuestionClassifier.enrich(
                    raw = item.data.copy(text = q, correctAnswer = a, options = emptyList(), correctOptionIndex = null),
                    allowInferSection = true,
                    smartClassify = true
                )
                QuestionQualityAndDedupEngine.evaluateItem(
                    raw = enriched,
                    sourceLabel = "${item.sourceLabel} (جزء ${idx + 1})",
                    originEngine = ReviewOriginEngine.HYBRID_REPAIRED
                )
            }
        } else {
            val mergedOpts = patch.options ?: item.data.options
            val mergedType = patch.questionType ?: item.data.questionType
            val mergedSec = patch.sectionId ?: item.data.sectionId
            val mergedIdx = patch.correctOptionIndex?.takeIf { it in mergedOpts.indices }
                ?: item.data.correctOptionIndex?.takeIf { it in mergedOpts.indices }
            val mergedAns = patch.correctAnswer
                ?: mergedIdx?.let { mergedOpts[it] }
                ?: item.data.correctAnswer
            val updatedData = item.data.copy(
                text = patch.text ?: item.data.text,
                correctAnswer = mergedAns,
                options = mergedOpts,
                correctOptionIndex = mergedIdx,
                questionType = mergedType,
                sectionId = mergedSec,
                category = patch.category ?: item.data.category,
                surahName = patch.surahName ?: item.data.surahName,
                ayahNumber = patch.ayahNumber ?: item.data.ayahNumber,
                requiredLetter = patch.requiredLetter ?: item.data.requiredLetter
            )
            listOf(
                QuestionQualityAndDedupEngine.evaluateItem(
                    raw = updatedData,
                    sourceLabel = item.sourceLabel,
                    originEngine = ReviewOriginEngine.HYBRID_REPAIRED,
                    existingId = item.id,
                    duplicateMatch = item.duplicateMatch,
                    lowOcrFlag = false,
                    sectionUncertainFlag = false,
                    explicitConfidence = patch.confidence,
                    existingPatch = null,
                    isManuallyKeptDuplicate = item.isManuallyKeptDuplicate,
                    isUserSkipped = false
                )
            )
        }
    }

    fun updateItem(itemId: String, updatedData: QuestionImport) {
        mutateReviewItems { items ->
            items.map { item ->
                if (item.id == itemId) {
                    QuestionQualityAndDedupEngine.evaluateItem(
                        raw = updatedData,
                        sourceLabel = item.sourceLabel,
                        originEngine = item.originEngine,
                        existingId = item.id,
                        duplicateMatch = null,
                        lowOcrFlag = false,
                        sectionUncertainFlag = false,
                        isManuallyKeptDuplicate = item.isManuallyKeptDuplicate,
                        isUserSkipped = false
                    )
                } else item
            }
        }
    }

    fun assignSectionToVisibleItems(visibleIds: Set<String>, sectionId: Int) {
        if (sectionId !in 1..9 || visibleIds.isEmpty()) return
        mutateReviewItems { items ->
            items.map { item ->
                if (item.id in visibleIds && !item.isUserSkipped) {
                    QuestionQualityAndDedupEngine.evaluateItem(
                        raw = item.data.copy(sectionId = sectionId),
                        sourceLabel = item.sourceLabel,
                        originEngine = item.originEngine,
                        existingId = item.id,
                        duplicateMatch = item.duplicateMatch,
                        lowOcrFlag = item.lowOcrFlag,
                        sectionUncertainFlag = false,
                        existingPatch = item.suggestedPatch,
                        isManuallyKeptDuplicate = item.isManuallyKeptDuplicate,
                        isUserSkipped = false
                    )
                } else item
            }
        }
    }

    fun repairIncompleteWithGemini() {
        val cur = _state.value as? ImportState.Review ?: return
        val extractor = geminiExtractor ?: run {
            _state.value = cur.copy(aiErrorMessage = "محرك Gemini غير مهيأ حالياً.")
            return
        }
        val incomplete = cur.items.filter { it.status == ReviewItemStatus.NEEDS_REVIEW }
        if (incomplete.isEmpty()) {
            viewModelScope.launch { _events.send(ImportEvent.Message("لا توجد أسئلة ناقصة لإصلاحها.")) }
            return
        }
        _state.value = cur.copy(isAiRepairing = true, aiErrorMessage = null)
        viewModelScope.launch {
            try {
                val mergedPatches = mutableMapOf<String, com.example.domain.model.QuestionSuggestedPatch>()
                incomplete.chunked(AI_REPAIR_CHUNK_SIZE).forEach { chunk ->
                    mergedPatches += extractor.suggestRepairsForIncomplete(chunk)
                }
                val latest = _state.value as? ImportState.Review ?: return@launch
                val updatedItems = latest.items.map { item ->
                    val patch = mergedPatches[item.id]
                    if (patch != null) item.copy(suggestedPatch = patch) else item
                }
                val next = latest.copy(
                    items = updatedItems,
                    isAiRepairing = false,
                    aiErrorMessage = null,
                    activeFilter = ReviewFilterTab.HAS_SUGGESTION
                )
                _state.value = next
                persistDraftAsync(next)
                _events.send(ImportEvent.Message("تم إعداد ${mergedPatches.size} اقتراح إصلاح من Gemini للمراجعة."))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "AI repair failed", e)
                val latest = _state.value as? ImportState.Review ?: return@launch
                _state.value = latest.copy(
                    isAiRepairing = false,
                    aiErrorMessage = GeminiQuestionExtractor.describeAiErrorArabic(e)
                )
            }
        }
    }

    private fun mutateReviewItems(transform: (List<QuestionReviewItem>) -> List<QuestionReviewItem>) {
        val cur = _state.value as? ImportState.Review ?: return
        val next = cur.copy(items = transform(cur.items))
        _state.value = next
        persistDraftAsync(next)
    }

    private fun persistDraftAsync(review: ImportState.Review) {
        val storage = draftStorage ?: return
        val snapshot = ImportDraftSession(
            draftId = activeDraftId,
            sourceName = review.sourceName,
            savedAtMillis = System.currentTimeMillis(),
            items = review.items,
            failedUnits = review.failedUnits
        )
        viewModelScope.launch(Dispatchers.IO) {
            runCatching { storage.saveDraft(snapshot) }
        }
    }

    fun exportTemplate(ext: String) {
        val exporter = templateExporter ?: return
        viewModelScope.launch {
            runCatching { withContext(Dispatchers.IO) { exporter.exportTemplate(ext) } }
                .onSuccess { uri ->
                    val mime = when (ext.lowercase()) {
                        "json" -> "application/json"
                        "xlsx" -> "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
                        else -> "text/csv"
                    }
                    _events.send(ImportEvent.ShareTemplate(uri, mime))
                }
                .onFailure { e ->
                    _events.send(ImportEvent.Message(e.message ?: "تعذر إنشاء القالب"))
                }
        }
    }

    fun confirmSaveReadyItems(keepRemainingAsDraft: Boolean = true) {
        val review = _state.value as? ImportState.Review ?: return
        val readyItems = review.items.filter { it.canSaveDirectly }
        if (readyItems.isEmpty()) {
            viewModelScope.launch { _events.send(ImportEvent.Message("لا توجد أسئلة جاهزة للحفظ بعد.")) }
            return
        }
        val remainingIncomplete = review.items.filter { it.status == ReviewItemStatus.NEEDS_REVIEW }
        val cfg = _config.value

        _state.value = ImportState.Importing(doneCount = 0, totalCount = readyItems.size)
        viewModelScope.launch {
            try {
                val allIds = mutableListOf<Int>()
                val allData = mutableListOf<QuestionImport>()
                var saved = 0
                readyItems.map { it.data }.chunked(SAVE_CHUNK_SIZE).forEach { chunk ->
                    if (questionRepository != null) {
                        val pairs = questionRepository.importQuestionsAndReturnIds(chunk)
                        pairs.forEach { (q, id) ->
                            allData += q
                            allIds += id
                        }
                        saved += pairs.size
                    } else {
                        saved += importQuestions(chunk).getOrThrow()
                        allData += chunk
                    }
                    _state.value = ImportState.Importing(doneCount = saved, totalCount = readyItems.size)
                }

                val assignedCount = assignImportedQuestionsToDays(allData, allIds, cfg)
                auditRepository?.log(
                    operation = "SMART_IMPORT",
                    entityType = "question",
                    entityId = review.sourceName,
                    details = "استيراد $saved سؤال (متجاهَل: ${review.skippedCount}، مكرر: ${review.duplicateCount}، موزع: $assignedCount)"
                )

                val keptCount = if (keepRemainingAsDraft && remainingIncomplete.isNotEmpty()) {
                    withContext(Dispatchers.IO) {
                        draftStorage?.saveDraft(
                            ImportDraftSession(
                                draftId = activeDraftId,
                                sourceName = "${review.sourceName} (متبقي)",
                                savedAtMillis = System.currentTimeMillis(),
                                items = remainingIncomplete,
                                failedUnits = review.failedUnits
                            )
                        )
                    }
                    remainingIncomplete.size
                } else {
                    withContext(Dispatchers.IO) { draftStorage?.clearDraft() }
                    0
                }

                _state.value = ImportState.Done(
                    count = saved,
                    assignedCount = assignedCount,
                    remainingDraftCount = keptCount
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Save failed", e)
                _state.value = ImportState.Failed(e.message ?: "فشل حفظ الأسئلة")
            }
        }
    }

    private suspend fun assignImportedQuestionsToDays(
        items: List<QuestionImport>,
        insertedIds: List<Int>,
        cfg: ImportConfig
    ): Int {
        val planner = plannerRepository ?: return 0
        if (insertedIds.size != items.size || insertedIds.isEmpty()) return 0

        val assignments = mutableListOf<QuestionAssignment>()
        val remainingPairs = mutableListOf<Pair<Int, QuestionImport>>()
        items.forEachIndexed { idx, q ->
            val qId = insertedIds[idx]
            val explicitDay = q.targetDayId
            if (explicitDay != null && explicitDay in 1..30) {
                assignments += QuestionAssignment(dayId = explicitDay, sectionId = q.sectionId, questionId = qId)
            } else {
                remainingPairs += qId to q
            }
        }

        val targetDays: List<Int> = when (cfg.distributionMode) {
            ImportDistributionMode.BANK_ONLY -> emptyList()
            ImportDistributionMode.SMART_ALL_DAYS -> (1..30).toList()
            ImportDistributionMode.SPECIFIC_DAYS -> cfg.selectedDays.sorted()
        }

        if (targetDays.isNotEmpty() && remainingPairs.isNotEmpty()) {
            val perDay = cfg.questionsPerDay.coerceAtLeast(1)
            val maxAssignable = targetDays.size * perDay
            remainingPairs.take(maxAssignable).forEachIndexed { idx, (qId, q) ->
                val dayIndex = (idx / perDay).coerceIn(0, targetDays.lastIndex)
                assignments += QuestionAssignment(
                    dayId = targetDays[dayIndex],
                    sectionId = q.sectionId,
                    questionId = qId
                )
            }
        }
        return if (assignments.isNotEmpty()) planner.assignBatch(assignments) else 0
    }

    fun reset() {
        activeBatchJob?.cancel()
        activeBatchJob = null
        isBatchPaused = false
        _state.value = ImportState.Idle()
        refreshDraftSummary()
    }
}
