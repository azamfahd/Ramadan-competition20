package com.example.presentation.screens.questions

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.io.PdfAndImagePagePreparer
import com.example.di.appViewModel
import com.example.domain.model.BatchProgress
import com.example.domain.model.ImportEngineMode
import com.example.domain.model.SavedDraftSummary
import com.example.domain.model.SectionOptionInfo
import com.example.presentation.common.components.AppTopBar
import com.example.presentation.common.components.ScreenHelpIconButton
import com.example.presentation.theme.SuccessGreen
import com.example.presentation.theme.WarningAmber
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun ImportQuestionsScreen(
    onBackClick: () -> Unit,
    onDone: () -> Unit,
    viewModel: ImportQuestionsViewModel = appViewModel {
        ImportQuestionsViewModel(
            parsers = it.repositories.questionParsers,
            importQuestions = it.useCases.importQuestions,
            questionRepository = it.repositories.questionRepository,
            plannerRepository = it.repositories.plannerRepository,
            auditRepository = it.repositories.auditRepository,
            templateExporter = it.repositories.templateExporter,
            draftStorage = it.importDraftStorage,
            geminiExtractor = it.geminiQuestionExtractor
        )
    }
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val config by viewModel.config.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    var showPasteDialog by remember { mutableStateOf(false) }
    var pendingPdfInfo by remember { mutableStateOf<Triple<String, Uri, Int>?>(null) }
    val capturedPhotos = remember { mutableStateListOf<Uri>() }
    var activeCameraUri by remember { mutableStateOf<Uri?>(null) }
    var showCameraBatchDialog by remember { mutableStateOf(false) }

    val docPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        uri ?: return@rememberLauncherForActivityResult
        scope.launch {
            try {
                val fileName = withContext(Dispatchers.IO) { getDisplayName(context, uri) ?: "questions" }
                val ext = fileName.substringAfterLast('.', "").lowercase()
                if (ext == "pdf" || context.contentResolver.getType(uri) == "application/pdf") {
                    val cachedUri = withContext(Dispatchers.IO) {
                        PdfAndImagePagePreparer.copyPdfToCache(context, uri)
                    }
                    val pageCount = withContext(Dispatchers.IO) {
                        PdfAndImagePagePreparer.countPdfPages(context, cachedUri)
                    }.getOrThrow()
                    if (pageCount <= 0) {
                        snackbarHostState.showSnackbar("ملف PDF لا يحتوي أي صفحات.")
                    } else if (pageCount == 1) {
                        viewModel.parsePdfPages(context, fileName, cachedUri, 1, 1)
                    } else {
                        pendingPdfInfo = Triple(fileName, cachedUri, pageCount)
                    }
                } else {
                    val bytes = withContext(Dispatchers.IO) {
                        context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                            ?: throw IllegalStateException("تعذر فتح الملف")
                    }
                    viewModel.parseBytes(fileName, bytes)
                }
            } catch (e: Exception) {
                snackbarHostState.showSnackbar(e.message ?: "فشل قراءة الملف")
            }
        }
    }

    val photoPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickMultipleVisualMedia(maxItems = 20)
    ) { uris: List<Uri> ->
        if (uris.isNotEmpty()) {
            viewModel.parseImageUris(context, "صور الكتب والملاحظات (${uris.size})", uris)
        }
    }

    val cameraLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.TakePicture()
    ) { saved ->
        val uri = activeCameraUri
        if (saved && uri != null) {
            capturedPhotos += uri
            showCameraBatchDialog = true
        }
    }

    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            when (event) {
                is ImportEvent.Message -> snackbarHostState.showSnackbar(event.text)
                is ImportEvent.ShareTemplate -> {
                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                        type = event.mimeType
                        putExtra(Intent.EXTRA_STREAM, Uri.parse(event.uriString))
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    runCatching {
                        context.startActivity(Intent.createChooser(shareIntent, "مشاركة أو حفظ قالب الأسئلة"))
                    }.onFailure {
                        snackbarHostState.showSnackbar("تم حفظ القالب في ذاكرة التطبيق المؤقتة")
                    }
                }
            }
        }
    }

    Scaffold(
        topBar = {
            AppTopBar(
                title = "الاستيراد الذكي للأسئلة",
                onBack = onBackClick,
                actions = {
                    ScreenHelpIconButton(
                        title = "دليل الاستيراد الذكي",
                        description = "استورد مئات أو آلاف الأسئلة من PDF أو الصور أو الكاميرا أو Excel/CSV/JSON أو النص المنسوخ.",
                        bullets = listOf(
                            "الوضع المحلي يعمل فوراً دون إنترنت، ووضع Gemini الاختياري يقرأ PDF والصور وخط اليد دون أي مفتاح API.",
                            "تظهر جميع الأسئلة داخل صندوق المراجعة الذكية لكشف النواقص والمكررات والتعديل قبل الحفظ.",
                            "يمكنك استخدام زر (إصلاح الناقص بالذكاء) لإرسال الأسئلة الناقصة فقط وتوفير الوقت والبيانات."
                        ),
                        testTag = "import_help_button"
                    )
                }
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 760.dp)
                    .padding(16.dp)
            ) {
                val distributionSummary = when (config.distributionMode) {
                    ImportDistributionMode.BANK_ONLY -> "حفظ في بنك الأسئلة فقط"
                    ImportDistributionMode.SMART_ALL_DAYS ->
                        "توزيع ذكي على الأيام (1–30) بمعدل ${config.questionsPerDay} أسئلة/يوم"
                    ImportDistributionMode.SPECIFIC_DAYS ->
                        "توزيع على ${config.selectedDays.size} يوم بمعدل ${config.questionsPerDay} أسئلة/يوم"
                }

                when (val s = state) {
                    is ImportState.Idle -> SmartImportIdleView(
                        savedDraft = s.savedDraft,
                        config = config,
                        onResumeDraft = viewModel::resumeSavedDraft,
                        onDiscardDraft = viewModel::discardSavedDraft,
                        onChangeEngine = viewModel::setEngineMode,
                        onToggleSmart = viewModel::setSmartClassify,
                        onToggleDup = viewModel::setSkipDuplicates,
                        onChangeMode = viewModel::setDistributionMode,
                        onChangePerDay = viewModel::setQuestionsPerDay,
                        onToggleDay = viewModel::toggleSelectedDay,
                        onSelectAllDays = { viewModel.selectDayRange(1..30) },
                        onChangeFixedSection = viewModel::setFixedSectionId,
                        onExportTemplate = viewModel::exportTemplate,
                        onPasteText = { showPasteDialog = true },
                        onPickPdfOrFile = {
                            docPicker.launch(
                                arrayOf(
                                    "application/pdf",
                                    "text/csv",
                                    "text/comma-separated-values",
                                    "application/json",
                                    "text/plain",
                                    "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                                    "application/octet-stream",
                                    "*/*"
                                )
                            )
                        },
                        onPickImages = {
                            photoPicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        onOpenCamera = {
                            runCatching {
                                val (_, targetUri) = PdfAndImagePagePreparer.createCameraCaptureTarget(context)
                                activeCameraUri = targetUri
                                cameraLauncher.launch(targetUri)
                            }.onFailure {
                                scope.launch { snackbarHostState.showSnackbar("تعذر فتح الكاميرا على هذا الجهاز.") }
                            }
                        }
                    )
                    is ImportState.Processing -> ProcessingBatchView(
                        progress = s.progress,
                        onTogglePause = viewModel::togglePauseBatch,
                        onCancel = viewModel::cancelBatch
                    )
                    is ImportState.Review -> ImportReviewInboxView(
                        state = s,
                        distributionSummary = distributionSummary,
                        onSelectFilter = viewModel::setReviewFilter,
                        onSearchChange = viewModel::setReviewSearchQuery,
                        onSkipAllDuplicates = viewModel::skipAllDuplicates,
                        onAcceptAllSuggestions = viewModel::acceptAllHighConfidenceSuggestions,
                        onRepairIncompleteWithAi = viewModel::repairIncompleteWithGemini,
                        onRetryFailedUnits = { viewModel.retryFailedUnits(context) },
                        onAssignSectionToFiltered = viewModel::assignSectionToVisibleItems,
                        onToggleSkip = viewModel::toggleSkipItem,
                        onKeepDuplicate = viewModel::keepDuplicate,
                        onQuickCorrectOption = viewModel::setQuickCorrectOption,
                        onApplySuggestion = viewModel::applySuggestion,
                        onDismissSuggestion = viewModel::dismissSuggestion,
                        onEditItem = viewModel::updateItem,
                        onConfirmSave = viewModel::confirmSaveReadyItems,
                        onCancel = viewModel::reset
                    )
                    is ImportState.Importing -> SavingProgressView(s.doneCount, s.totalCount)
                    is ImportState.Done -> DoneView(
                        savedCount = s.count,
                        assignedCount = s.assignedCount,
                        remainingDraftCount = s.remainingDraftCount,
                        onResumeDraft = viewModel::resumeSavedDraft,
                        onFinish = onDone
                    )
                    is ImportState.Failed -> FailedView(s.message, onRetry = viewModel::reset)
                }
            }
        }
    }

    if (showPasteDialog) {
        var pasted by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showPasteDialog = false },
            title = { Text("لصق أسئلة نصية") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "الصق عشرات أو آلاف الأسئلة بأي صيغة (حتى غير مرتبة). سيحتفظ الصندوق بالأسئلة الناقصة للمراجعة بدلاً من إسقاطها.",
                        style = MaterialTheme.typography.bodySmall
                    )
                    OutlinedTextField(
                        value = pasted,
                        onValueChange = { pasted = it },
                        placeholder = { Text("س: ما أول سورة في القرآن؟\nج: الفاتحة\n\nس: عاصمة اليمن؟\nأ) عدن\nب) صنعاء\nج) تعز") },
                        minLines = 6,
                        maxLines = 12,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("import_paste_text_field")
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showPasteDialog = false
                        viewModel.parsePastedText(pasted)
                    },
                    enabled = pasted.isNotBlank(),
                    modifier = Modifier.testTag("import_paste_analyze_button")
                ) { Text("تحليل إلى صندوق المراجعة") }
            },
            dismissButton = { TextButton(onClick = { showPasteDialog = false }) { Text("إلغاء") } }
        )
    }

    pendingPdfInfo?.let { (name, uri, totalPages) ->
        var startPage by remember(uri) { mutableIntStateOf(1) }
        var endPage by remember(uri) { mutableIntStateOf(minOf(totalPages, 10)) }
        AlertDialog(
            onDismissRequest = { pendingPdfInfo = null },
            title = { Text("نطاق صفحات PDF ($totalPages صفحة)") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "الملف: $name\nللسرعة والدقة يمكنك تحليل كل الصفحات أو البدء بنطاق محدد (يستخدم محرك Gemini لقراءة النص والجداول وخط اليد).",
                        style = MaterialTheme.typography.bodySmall
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("من صفحة:")
                        Stepper(startPage, onMinus = { startPage = (startPage - 1).coerceAtLeast(1) }, onPlus = { startPage = (startPage + 1).coerceAtMost(endPage) })
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("إلى صفحة:")
                        Stepper(endPage, onMinus = { endPage = (endPage - 1).coerceAtLeast(startPage) }, onPlus = { endPage = (endPage + 1).coerceAtMost(totalPages) })
                    }
                    TextButton(
                        onClick = {
                            startPage = 1
                            endPage = totalPages
                        }
                    ) { Text("تحديد كل الصفحات (1–$totalPages)") }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        pendingPdfInfo = null
                        viewModel.parsePdfPages(context, name, uri, startPage, endPage)
                    }
                ) { Text("بدء التحليل (${endPage - startPage + 1} صفحة)") }
            },
            dismissButton = { TextButton(onClick = { pendingPdfInfo = null }) { Text("إلغاء") } }
        )
    }

    if (showCameraBatchDialog) {
        AlertDialog(
            onDismissRequest = { showCameraBatchDialog = false },
            title = { Text("تم التقاط ${capturedPhotos.size} صفحة") },
            text = {
                Text("هل تريد التقاط صفحة أخرى من الكتاب/الأوراق قبل التحليل الذكي، أم البدء بالتحليل الآن؟")
            },
            confirmButton = {
                Button(
                    onClick = {
                        showCameraBatchDialog = false
                        val list = capturedPhotos.toList()
                        capturedPhotos.clear()
                        viewModel.parseImageUris(context, "تصوير مباشر (${list.size} صفحة)", list)
                    }
                ) { Text("تحليل الآن (${capturedPhotos.size})") }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton(
                        onClick = {
                            showCameraBatchDialog = false
                            runCatching {
                                val (_, targetUri) = PdfAndImagePagePreparer.createCameraCaptureTarget(context)
                                activeCameraUri = targetUri
                                cameraLauncher.launch(targetUri)
                            }
                        }
                    ) { Text("تصوير صفحة إضافية") }
                    TextButton(
                        onClick = {
                            showCameraBatchDialog = false
                            capturedPhotos.clear()
                        }
                    ) { Text("إلغاء") }
                }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun SmartImportIdleView(
    savedDraft: SavedDraftSummary?,
    config: ImportConfig,
    onResumeDraft: () -> Unit,
    onDiscardDraft: () -> Unit,
    onChangeEngine: (ImportEngineMode) -> Unit,
    onToggleSmart: (Boolean) -> Unit,
    onToggleDup: (Boolean) -> Unit,
    onChangeMode: (ImportDistributionMode) -> Unit,
    onChangePerDay: (Int) -> Unit,
    onToggleDay: (Int) -> Unit,
    onSelectAllDays: () -> Unit,
    onChangeFixedSection: (Int?) -> Unit,
    onExportTemplate: (String) -> Unit,
    onPasteText: () -> Unit,
    onPickPdfOrFile: () -> Unit,
    onPickImages: () -> Unit,
    onOpenCamera: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Saved Draft Banner
        savedDraft?.let { draft ->
            Card(
                colors = CardDefaults.cardColors(containerColor = WarningAmber.copy(alpha = 0.12f)),
                border = BorderStroke(1.dp, WarningAmber.copy(alpha = 0.5f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Filled.History, contentDescription = null, tint = WarningAmber)
                        Text("لديك مسودة مراجعة محفوظة", fontWeight = FontWeight.Bold, color = WarningAmber)
                    }
                    Text(
                        "${draft.sourceName} • ${draft.totalCount} سؤال (${draft.readyCount} جاهز، ${draft.needsReviewCount} ناقص)",
                        style = MaterialTheme.typography.bodySmall
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = onResumeDraft, modifier = Modifier.heightIn(min = 48.dp)) {
                            Text("متابعة المراجعة")
                        }
                        TextButton(onClick = onDiscardDraft, modifier = Modifier.heightIn(min = 48.dp)) {
                            Text("حذف المسودة")
                        }
                    }
                }
            }
        }

        // Source Selector Cards
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("اختر مصدر الأسئلة", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SourceActionCard(
                        icon = Icons.Filled.PictureAsPdf,
                        title = "ملف PDF",
                        subtitle = "مطبوع أو ممسوح",
                        onClick = onPickPdfOrFile,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("import_source_pdf_button")
                    )
                    SourceActionCard(
                        icon = Icons.Filled.UploadFile,
                        title = "Excel / CSV / JSON",
                        subtitle = "آلاف الأسئلة فوراً",
                        onClick = onPickPdfOrFile,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("import_source_file_button")
                    )
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SourceActionCard(
                        icon = Icons.Filled.PhotoLibrary,
                        title = "صور الكتب",
                        subtitle = "حتى 20 صورة دفعة",
                        onClick = onPickImages,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("import_source_images_button")
                    )
                    SourceActionCard(
                        icon = Icons.Filled.CameraAlt,
                        title = "تصوير الكاميرا",
                        subtitle = "صفحات وخط يدوي",
                        onClick = onOpenCamera,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("import_source_camera_button")
                    )
                }
                OutlinedButton(
                    onClick = onPasteText,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("import_source_paste_button")
                ) {
                    Icon(Icons.Filled.ContentPaste, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("لصق نص حر غير مرتب (حتى آلاف الأسطر)")
                }
            }
        }

        // Hybrid Engine Mode Selector
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.35f)),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.45f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                    Text("محرك الاستخراج والتصنيف", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                }
                ImportEngineMode.entries.forEach { mode ->
                    Surface(
                        onClick = { onChangeEngine(mode) },
                        shape = RoundedCornerShape(12.dp),
                        color = if (config.engineMode == mode) {
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                        } else MaterialTheme.colorScheme.surface,
                        border = BorderStroke(
                            width = if (config.engineMode == mode) 1.5.dp else 1.dp,
                            color = if (config.engineMode == mode) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            RadioButton(selected = config.engineMode == mode, onClick = { onChangeEngine(mode) })
                            Column(modifier = Modifier.weight(1f)) {
                                Text(mode.labelAr, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                                Text(mode.subtitleAr, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        }

        // Smart Rules & Distribution
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("إعدادات الفحص والتوزيع", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("التعرف التلقائي على النوع والفقرة والسورة والحرف", modifier = Modifier.weight(1f))
                    Switch(checked = config.smartClassify, onCheckedChange = onToggleSmart)
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("كشف وتمييز الأسئلة المكررة والمتشابهة", modifier = Modifier.weight(1f))
                    Switch(checked = config.skipDuplicates, onCheckedChange = onToggleDup)
                }

                var secExpanded by remember { mutableStateOf(false) }
                val secLabel = config.fixedSectionId?.let { id ->
                    SectionOptionInfo.defaults.firstOrNull { it.id == id }?.let { "الفقرة ${it.id}: ${it.name}" }
                } ?: "تلقائي (حسب نوع كل سؤال)"
                ExposedDropdownMenuBox(expanded = secExpanded, onExpandedChange = { secExpanded = it }) {
                    OutlinedTextField(
                        value = secLabel,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("تعيين الفقرة") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(secExpanded) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                    )
                    ExposedDropdownMenu(expanded = secExpanded, onDismissRequest = { secExpanded = false }) {
                        DropdownMenuItem(
                            text = { Text("تلقائي (حسب نوع كل سؤال)") },
                            onClick = { onChangeFixedSection(null); secExpanded = false }
                        )
                        SectionOptionInfo.defaults.forEach { sec ->
                            DropdownMenuItem(
                                text = { Text("الفقرة ${sec.id}: ${sec.name}") },
                                onClick = { onChangeFixedSection(sec.id); secExpanded = false }
                            )
                        }
                    }
                }

                Text("التوزيع بعد الحفظ:", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                ImportDistributionMode.entries.forEach { mode ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        RadioButton(selected = config.distributionMode == mode, onClick = { onChangeMode(mode) })
                        Text(mode.labelAr)
                    }
                }
                if (config.distributionMode != ImportDistributionMode.BANK_ONLY) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("عدد الأسئلة لكل يوم:")
                        Stepper(
                            value = config.questionsPerDay,
                            onMinus = { onChangePerDay(config.questionsPerDay - 1) },
                            onPlus = { onChangePerDay(config.questionsPerDay + 1) }
                        )
                    }
                }
                if (config.distributionMode == ImportDistributionMode.SPECIFIC_DAYS) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("الأيام المحددة (${config.selectedDays.size})", style = MaterialTheme.typography.labelMedium)
                        TextButton(onClick = onSelectAllDays) { Text("كل الأيام") }
                    }
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        (1..30).forEach { day ->
                            FilterChip(
                                selected = day in config.selectedDays,
                                onClick = { onToggleDay(day) },
                                label = { Text("$day") },
                                modifier = Modifier.heightIn(min = 48.dp)
                            )
                        }
                    }
                }
            }
        }

        // Templates row
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("قوالب ملفات جاهزة للاستيراد السريع", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { onExportTemplate("csv") }, modifier = Modifier.weight(1f).heightIn(min = 48.dp)) {
                        Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("CSV")
                    }
                    OutlinedButton(onClick = { onExportTemplate("xlsx") }, modifier = Modifier.weight(1f).heightIn(min = 48.dp)) {
                        Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Excel")
                    }
                    OutlinedButton(onClick = { onExportTemplate("json") }, modifier = Modifier.weight(1f).heightIn(min = 48.dp)) {
                        Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("JSON")
                    }
                }
            }
        }
    }
}

@Composable
private fun SourceActionCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.3f)),
        modifier = modifier.heightIn(min = 84.dp)
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(26.dp))
            Text(title, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
            Text(subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
        }
    }
}

@Composable
private fun Stepper(value: Int, onMinus: () -> Unit, onPlus: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        IconButton(onClick = onMinus) { Icon(Icons.Filled.Remove, contentDescription = "إنقاص") }
        Text(value.toString(), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        IconButton(onClick = onPlus) { Icon(Icons.Filled.Add, contentDescription = "زيادة") }
    }
}

@Composable
private fun ProcessingBatchView(
    progress: BatchProgress,
    onTogglePause: () -> Unit,
    onCancel: () -> Unit
) {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                CircularProgressIndicator()
                Text(progress.sourceName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(progress.statusMessage, style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center)
                if (progress.totalUnits > 1) {
                    LinearProgressIndicator(
                        progress = { progress.fraction },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text(
                        "التقدم: ${progress.processedUnits} / ${progress.totalUnits} • مستخرج: ${progress.extractedCount} • متعثر: ${progress.failedUnits}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (progress.totalUnits > 1) {
                        OutlinedButton(onClick = onTogglePause, modifier = Modifier.heightIn(min = 48.dp)) {
                            Icon(
                                if (progress.isPaused) Icons.Filled.PlayArrow else Icons.Filled.Pause,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(if (progress.isPaused) "استئناف" else "إيقاف مؤقت")
                        }
                    }
                    TextButton(onClick = onCancel, modifier = Modifier.heightIn(min = 48.dp)) {
                        Text("إلغاء")
                    }
                }
            }
        }
    }
}

@Composable
private fun SavingProgressView(done: Int, total: Int) {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
            CircularProgressIndicator()
            Text("جارٍ حفظ الأسئلة في البنك...", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            if (total > 0) {
                LinearProgressIndicator(
                    progress = { (done.toFloat() / total.toFloat()).coerceIn(0f, 1f) },
                    modifier = Modifier.width(240.dp)
                )
                Text("$done / $total", style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

@Composable
private fun DoneView(
    savedCount: Int,
    assignedCount: Int,
    remainingDraftCount: Int,
    onResumeDraft: () -> Unit,
    onFinish: () -> Unit
) {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = SuccessGreen, modifier = Modifier.size(56.dp))
                Text("تم حفظ $savedCount سؤالاً بنجاح!", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                if (assignedCount > 0) {
                    Text("وتم توزيع $assignedCount سؤالاً تلقائياً على الأيام المحددة.", style = MaterialTheme.typography.bodyMedium)
                }
                if (remainingDraftCount > 0) {
                    Text(
                        "تم الاحتفاظ بـ $remainingDraftCount سؤالاً ناقصاً في المسودة لإكمالها لاحقاً.",
                        color = WarningAmber,
                        textAlign = TextAlign.Center
                    )
                    OutlinedButton(onClick = onResumeDraft, modifier = Modifier.heightIn(min = 48.dp)) {
                        Text("إكمال المسودة المتبقية الآن")
                    }
                }
                Button(onClick = onFinish, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text("العودة إلى بنك الأسئلة")
                }
            }
        }
    }
}

@Composable
private fun FailedView(message: String, onRetry: () -> Unit) {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Card(
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.5f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(Icons.Filled.Error, contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(48.dp))
                Text(message, textAlign = TextAlign.Center, style = MaterialTheme.typography.bodyLarge)
                Button(onClick = onRetry, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text("حاول مجدداً")
                }
            }
        }
    }
}

private fun getDisplayName(context: Context, uri: Uri): String? = runCatching {
    context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
        if (c.moveToFirst()) c.getString(0) else null
    }
}.getOrNull()
