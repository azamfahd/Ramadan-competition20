package com.example.presentation.screens.questions

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.io.CsvQuestionParser
import com.example.data.io.JsonQuestionParser
import com.example.data.io.ParseError
import com.example.data.io.ParseResult
import com.example.data.io.ParsedQuestion
import com.example.data.io.QuestionParser
import com.example.data.io.QuestionTemplateExporter
import com.example.data.io.SmartQuestionClassifier
import com.example.data.io.SmartTextQuestionParser
import com.example.data.io.XlsxQuestionParser
import com.example.domain.model.QuestionAssignment
import com.example.domain.repository.AuditRepository
import com.example.domain.repository.PlannerRepository
import com.example.domain.repository.QuestionRepository
import com.example.domain.usecase.question.ImportQuestionsUseCase
import com.example.domain.util.ArabicTextNormalizer
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class ImportDistributionMode(val labelAr: String) {
    BANK_ONLY("حفظ في بنك الأسئلة فقط"),
    SMART_ALL_DAYS("توزيع ذكي على كل الأيام (1–30)"),
    SPECIFIC_DAYS("تخصيص لأيام محددة")
}

data class ImportConfig(
    val smartClassify: Boolean = true,
    val skipDuplicates: Boolean = true,
    val distributionMode: ImportDistributionMode = ImportDistributionMode.SMART_ALL_DAYS,
    val questionsPerDay: Int = 5,
    val selectedDays: Set<Int> = setOf(1, 2, 3),
    val fixedSectionId: Int? = null
)

sealed interface ImportState {
    data object Idle : ImportState
    data class Preview(
        val fileName: String,
        val valid: List<ParsedQuestion>,
        val errors: List<ParseError>,
        val skippedDuplicatesCount: Int = 0
    ) : ImportState {
        val canImport: Boolean get() = valid.isNotEmpty()
    }
    data object Importing : ImportState
    data class Done(val count: Int, val assignedCount: Int = 0) : ImportState
    data class Failed(val message: String) : ImportState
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
    private val templateExporter: QuestionTemplateExporter? = null
) : ViewModel() {

    private val parserByExt: Map<String, QuestionParser> =
        parsers.flatMap { p -> p.supportedExtensions.map { it.lowercase() to p } }.toMap()

    private val _config = MutableStateFlow(ImportConfig())
    val config: StateFlow<ImportConfig> = _config.asStateFlow()

    private val _state = MutableStateFlow<ImportState>(ImportState.Idle)
    val state: StateFlow<ImportState> = _state.asStateFlow()

    private val _events = Channel<ImportEvent>(Channel.BUFFERED)
    val events = _events.receiveAsFlow()

    fun setSmartClassify(enabled: Boolean) = _config.update { it.copy(smartClassify = enabled) }
    fun setSkipDuplicates(enabled: Boolean) = _config.update { it.copy(skipDuplicates = enabled) }
    fun setDistributionMode(mode: ImportDistributionMode) = _config.update { it.copy(distributionMode = mode) }
    fun setQuestionsPerDay(count: Int) = _config.update { it.copy(questionsPerDay = count.coerceIn(1, 30)) }
    fun setFixedSectionId(sectionId: Int?) = _config.update { it.copy(fixedSectionId = sectionId) }

    fun toggleSelectedDay(dayId: Int) = _config.update { cfg ->
        val next = if (dayId in cfg.selectedDays) {
            if (cfg.selectedDays.size > 1) cfg.selectedDays - dayId else cfg.selectedDays
        } else {
            cfg.selectedDays + dayId
        }
        cfg.copy(selectedDays = next)
    }

    fun selectDayRange(days: Iterable<Int>) = _config.update {
        val set = days.filter { d -> d in 1..30 }.toSet()
        it.copy(selectedDays = if (set.isEmpty()) setOf(1) else set)
    }

    fun parseFile(fileName: String, content: String) {
        val ext = fileName.substringAfterLast('.', "").lowercase()
        val parser = parserByExt[ext]
        if (parser == null) {
            _state.value = ImportState.Failed(
                "صيغة غير مدعومة: .$ext (الصيغ المدعومة: ${(parserByExt.keys + "txt").distinct().joinToString("، ")})"
            )
            return
        }
        val cfg = _config.value
        val result = when (parser) {
            is CsvQuestionParser -> parser.parseWithOptions(content, smartClassify = cfg.smartClassify)
            is JsonQuestionParser -> parser.parseWithOptions(content, smartClassify = cfg.smartClassify)
            is SmartTextQuestionParser -> parser.parseSmartText(content, smartClassify = cfg.smartClassify)
            else -> parser.parse(content)
        }
        processParsedResult(fileName, result)
    }

    fun parseBytes(fileName: String, bytes: ByteArray) {
        val ext = fileName.substringAfterLast('.', "").lowercase()
        val cfg = _config.value
        if (ext == "xlsx") {
            val xlsxParser = (parserByExt["xlsx"] as? XlsxQuestionParser) ?: XlsxQuestionParser()
            val result = xlsxParser.parseBytes(bytes, smartClassify = cfg.smartClassify)
            processParsedResult(fileName, result)
        } else {
            parseFile(fileName, bytes.decodeToString())
        }
    }

    fun parsePastedText(rawText: String) {
        val cfg = _config.value
        val result = SmartTextQuestionParser().parseSmartText(rawText, smartClassify = cfg.smartClassify)
        processParsedResult("نص مُلصق", result)
    }

    private fun processParsedResult(sourceName: String, result: ParseResult) {
        viewModelScope.launch {
            val cfg = _config.value
            val existingTexts = runCatching { questionRepository?.getExistingTexts().orEmpty() }
                .getOrDefault(emptyList())
            val seenInBatch = mutableListOf<String>()
            val filteredValid = mutableListOf<ParsedQuestion>()
            var dupCount = 0

            result.valid.forEach { parsed ->
                val rawData = parsed.data
                val overrideSec = cfg.fixedSectionId
                val updated = if (overrideSec != null && overrideSec in 1..9) {
                    SmartQuestionClassifier.enrich(
                        raw = rawData.copy(sectionId = overrideSec),
                        allowInferSection = false,
                        smartClassify = cfg.smartClassify
                    )
                } else {
                    rawData
                }

                val isDup = cfg.skipDuplicates && (
                    existingTexts.any { ArabicTextNormalizer.isNearDuplicate(updated.text, it) } ||
                        seenInBatch.any { ArabicTextNormalizer.isNearDuplicate(updated.text, it) }
                    )
                if (isDup) {
                    dupCount++
                } else {
                    seenInBatch += updated.text
                    filteredValid += parsed.copy(data = updated)
                }
            }

            _state.value = ImportState.Preview(
                fileName = sourceName,
                valid = filteredValid,
                errors = result.errors,
                skippedDuplicatesCount = dupCount
            )
        }
    }

    fun exportTemplate(ext: String) {
        val exporter = templateExporter ?: return
        viewModelScope.launch {
            runCatching { exporter.exportTemplate(ext) }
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

    fun confirmImport() {
        val preview = _state.value as? ImportState.Preview ?: return
        if (!preview.canImport) return

        val cfg = _config.value
        _state.value = ImportState.Importing
        viewModelScope.launch {
            val items = preview.valid.map { it.data }
            val outcome = runCatching {
                if (questionRepository != null) {
                    val pairs = questionRepository.importQuestionsAndReturnIds(items)
                    pairs.size to pairs.map { it.second }
                } else {
                    val count = importQuestions(items).getOrThrow()
                    count to emptyList()
                }
            }

            outcome
                .onSuccess { (count, insertedIds) ->
                    val assignedCount = assignImportedQuestionsToDays(
                        items = items,
                        insertedIds = insertedIds,
                        cfg = cfg
                    )
                    auditRepository?.log(
                        operation = "SMART_IMPORT",
                        entityType = "question",
                        entityId = preview.fileName,
                        details = "استيراد $count سؤال (مكرر متجاهل: ${preview.skippedDuplicatesCount}، موزع للأيام: $assignedCount)"
                    )
                    _state.value = ImportState.Done(count, assignedCount)
                    val msg = if (assignedCount > 0) {
                        "تم استيراد $count سؤال وتوزيع $assignedCount على الأيام"
                    } else {
                        "تم استيراد $count سؤالاً بنجاح"
                    }
                    _events.send(ImportEvent.Message(msg))
                }
                .onFailure { err ->
                    _state.value = ImportState.Failed(err.message ?: "فشل الاستيراد")
                }
        }
    }

    private suspend fun assignImportedQuestionsToDays(
        items: List<com.example.domain.model.QuestionImport>,
        insertedIds: List<Int>,
        cfg: ImportConfig
    ): Int {
        val planner = plannerRepository ?: return 0
        if (insertedIds.size != items.size || insertedIds.isEmpty()) return 0

        val assignments = mutableListOf<QuestionAssignment>()
        // 1. Honor explicit targetDayId from file first
        val remainingPairs = mutableListOf<Pair<Int, com.example.domain.model.QuestionImport>>()
        items.forEachIndexed { idx, q ->
            val qId = insertedIds[idx]
            val explicitDay = q.targetDayId
            if (explicitDay != null && explicitDay in 1..30) {
                assignments += QuestionAssignment(dayId = explicitDay, sectionId = q.sectionId, questionId = qId)
            } else {
                remainingPairs += qId to q
            }
        }

        // 2. Apply distribution mode to remaining questions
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
        _state.value = ImportState.Idle
    }
}
