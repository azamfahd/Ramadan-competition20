package com.example.presentation.screens.questions

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Error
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
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.io.ParseError
import com.example.data.io.ParsedQuestion
import com.example.di.appViewModel
import com.example.presentation.common.components.AppTopBar
import com.example.presentation.common.components.ScreenHelpIconButton
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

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
            templateExporter = it.repositories.templateExporter
        )
    }
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val config by viewModel.config.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    var showPasteDialog by remember { mutableStateOf(false) }

    val picker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        uri ?: return@rememberLauncherForActivityResult
        try {
            val bytes = context.contentResolver.openInputStream(uri)
                ?.use { it.readBytes() }
                ?: throw IllegalStateException("تعذر فتح الملف")
            val name = getDisplayName(context, uri) ?: "questions.csv"
            viewModel.parseBytes(name, bytes)
        } catch (e: Exception) {
            scope.launch {
                snackbarHostState.showSnackbar(e.message ?: "فشل قراءة الملف")
            }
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

    LaunchedEffect(state) {
        if (state is ImportState.Done) {
            delay(1_400)
            onDone()
        }
    }

    Scaffold(
        topBar = {
            AppTopBar(
                title = "الاستيراد الذكي للأسئلة",
                onBack = onBackClick,
                actions = {
                    ScreenHelpIconButton(
                        title = "دليل الاستيراد الذكي للأسئلة",
                        description = "يمكنك استيراد الأسئلة دفعة واحدة من ملفات CSV / Excel / JSON / TXT أو لصقها نصياً.",
                        bullets = listOf(
                            "التعرف الذكي يصنّف نوع السؤال (خيارات، صح وخطأ، قرآني، حرف، أمثال، تخمين) والفقرة المناسبة.",
                            "يمكنك تثبيت رقم الفقرة أو ترك التصنيف تلقائياً ثم توزيع الأسئلة على الـ 30 يوماً.",
                            "استخدم أزرار القوالب الجاهزة أسفل الشاشة للحصول على ملف نموذجي متوافق."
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
                    .widthIn(max = 720.dp)
                    .padding(16.dp)
            ) {
                when (val s = state) {
                    is ImportState.Idle -> SmartImportIdleView(
                        config = config,
                        onToggleSmart = viewModel::setSmartClassify,
                        onToggleDup = viewModel::setSkipDuplicates,
                        onChangeMode = viewModel::setDistributionMode,
                        onChangePerDay = viewModel::setQuestionsPerDay,
                        onToggleDay = viewModel::toggleSelectedDay,
                        onSelectAllDays = { viewModel.selectDayRange(1..30) },
                        onChangeFixedSection = viewModel::setFixedSectionId,
                        onExportTemplate = viewModel::exportTemplate,
                        onPasteText = { showPasteDialog = true },
                        onPickFile = {
                            picker.launch(
                                arrayOf(
                                    "text/csv",
                                    "text/comma-separated-values",
                                    "application/json",
                                    "text/plain",
                                    "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                                    "application/octet-stream",
                                    "*/*"
                                )
                            )
                        }
                    )
                    is ImportState.Preview -> PreviewView(
                        fileName = s.fileName,
                        valid = s.valid,
                        errors = s.errors,
                        skippedDuplicates = s.skippedDuplicatesCount,
                        distributionSummary = when (config.distributionMode) {
                            ImportDistributionMode.BANK_ONLY -> "حفظ في بنك الأسئلة فقط"
                            ImportDistributionMode.SMART_ALL_DAYS ->
                                "توزيع ذكي على الأيام (1–30) بمعدل ${config.questionsPerDay} أسئلة/يوم"
                            ImportDistributionMode.SPECIFIC_DAYS ->
                                "توزيع على ${config.selectedDays.size} يوم بمعدل ${config.questionsPerDay} أسئلة/يوم"
                        },
                        onConfirm = viewModel::confirmImport,
                        onCancel = viewModel::reset
                    )
                    is ImportState.Importing -> LoadingView("جارٍ التحليل والاستيراد والتوزيع...")
                    is ImportState.Done -> SuccessView(s.count, s.assignedCount)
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
                        text = "الصق أسئلة بأي صيغة (س: ... / ج: ... أو خيارات أ) ب) ج) د) وسيقوم المحلل بتصنيفها تلقائياً):",
                        style = MaterialTheme.typography.bodySmall
                    )
                    OutlinedTextField(
                        value = pasted,
                        onValueChange = { pasted = it },
                        placeholder = {
                            Text("س: من هو أول مؤذن في الإسلام؟\nأ) أبو بكر\nب) بلال بن رباح\nج) سلمان الفارسي\nج: بلال بن رباح")
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 160.dp)
                            .testTag("paste_import_text_input")
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showPasteDialog = false
                        viewModel.parsePastedText(pasted)
                    },
                    enabled = pasted.isNotBlank()
                ) {
                    Text("تحليل ومعاينة")
                }
            },
            dismissButton = {
                TextButton(onClick = { showPasteDialog = false }) { Text("إلغاء") }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun SmartImportIdleView(
    config: ImportConfig,
    onToggleSmart: (Boolean) -> Unit,
    onToggleDup: (Boolean) -> Unit,
    onChangeMode: (ImportDistributionMode) -> Unit,
    onChangePerDay: (Int) -> Unit,
    onToggleDay: (Int) -> Unit,
    onSelectAllDays: () -> Unit,
    onChangeFixedSection: (Int?) -> Unit,
    onExportTemplate: (String) -> Unit,
    onPasteText: () -> Unit,
    onPickFile: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Smart Recognition Settings Card
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Text("إعدادات الاستيراد الذكي", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("التعرف الذكي التلقائي", style = MaterialTheme.typography.bodyMedium)
                        Text(
                            "يكتشف نوع السؤال (خيارات/قرآني/صح وخطأ)، التصنيف، والفقرة المناسبة",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(checked = config.smartClassify, onCheckedChange = onToggleSmart)
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("منع التكرار تلقائياً", style = MaterialTheme.typography.bodyMedium)
                        Text(
                            "تخطي الأسئلة المكررة الموجودة مسبقاً في البنك",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(checked = config.skipDuplicates, onCheckedChange = onToggleDup)
                }

                // Fixed Section Override Dropdown
                var secExpanded by remember { mutableStateOf(false) }
                val secLabel = config.fixedSectionId?.let { "توجيه الكل للفقرة $it" } ?: "تلقائي (حسب الملف أو التحليل الذكي)"
                ExposedDropdownMenuBox(
                    expanded = secExpanded,
                    onExpandedChange = { secExpanded = !secExpanded }
                ) {
                    OutlinedTextField(
                        value = secLabel,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("تعيين الفقرة عند الاستيراد") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = secExpanded) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                    )
                    ExposedDropdownMenu(
                        expanded = secExpanded,
                        onDismissRequest = { secExpanded = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text("تلقائي (حسب الملف أو التحليل الذكي)") },
                            onClick = {
                                onChangeFixedSection(null)
                                secExpanded = false
                            }
                        )
                        (1..9).forEach { id ->
                            DropdownMenuItem(
                                text = { Text("توجيه للفقرة $id") },
                                onClick = {
                                    onChangeFixedSection(id)
                                    secExpanded = false
                                }
                            )
                        }
                    }
                }
            }
        }

        // Day Distribution Settings Card
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("توزيع الأسئلة على أيام المسابقة (1–30)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)

                ImportDistributionMode.entries.forEach { mode ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = config.distributionMode == mode,
                            onClick = { onChangeMode(mode) }
                        )
                        Text(mode.labelAr, style = MaterialTheme.typography.bodyMedium)
                    }
                }

                if (config.distributionMode != ImportDistributionMode.BANK_ONLY) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("عدد الأسئلة لكل يوم:", style = MaterialTheme.typography.bodyMedium)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = { onChangePerDay(config.questionsPerDay - 1) },
                                modifier = Modifier.testTag("import_per_day_minus")
                            ) {
                                Icon(Icons.Filled.Remove, contentDescription = "إنقاص")
                            }
                            Text(
                                text = "${config.questionsPerDay}",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            IconButton(
                                onClick = { onChangePerDay(config.questionsPerDay + 1) },
                                modifier = Modifier.testTag("import_per_day_plus")
                            ) {
                                Icon(Icons.Filled.Add, contentDescription = "زيادة")
                            }
                        }
                    }
                }

                if (config.distributionMode == ImportDistributionMode.SPECIFIC_DAYS) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("اختر الأيام المستهدفة (${config.selectedDays.size}):", style = MaterialTheme.typography.labelLarge)
                        TextButton(onClick = onSelectAllDays) { Text("تحديد الكل") }
                    }
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        (1..30).forEach { day ->
                            FilterChip(
                                selected = day in config.selectedDays,
                                onClick = { onToggleDay(day) },
                                label = { Text("$day") }
                            )
                        }
                    }
                }
            }
        }

        // Actions: File Picker & Paste Text
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Button(
                onClick = onPickFile,
                modifier = Modifier
                    .weight(1f)
                    .height(52.dp)
                    .testTag("pick_import_file_button"),
                shape = MaterialTheme.shapes.medium
            ) {
                Icon(Icons.Filled.UploadFile, contentDescription = null)
                Spacer(modifier = Modifier.size(6.dp))
                Text("اختيار ملف (CSV/JSON/XLSX/TXT)", maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            OutlinedButton(
                onClick = onPasteText,
                modifier = Modifier
                    .height(52.dp)
                    .testTag("paste_import_button"),
                shape = MaterialTheme.shapes.medium
            ) {
                Icon(Icons.Filled.ContentPaste, contentDescription = null)
                Spacer(modifier = Modifier.size(6.dp))
                Text("لصق نص")
            }
        }

        // Ready Templates Download
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("قوالب جاهزة للتعبئة (تشمل الخيارات والقرآني):", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("csv" to "قالب CSV", "xlsx" to "قالب Excel", "json" to "قالب JSON").forEach { (ext, label) ->
                        OutlinedButton(
                            onClick = { onExportTemplate(ext) },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.size(4.dp))
                            Text(label, maxLines = 1)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PreviewView(
    fileName: String,
    valid: List<ParsedQuestion>,
    errors: List<ParseError>,
    skippedDuplicates: Int,
    distributionSummary: String,
    onConfirm: () -> Unit,
    onCancel: () -> Unit
) {
    Column(modifier = Modifier.fillMaxSize()) {
        Text(
            text = fileName,
            style = MaterialTheme.typography.titleMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = "خطة التوزيع: $distributionSummary",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.primary
        )
        Spacer(modifier = Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            StatCard(
                label = "صالحة",
                value = valid.size,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.weight(1f)
            )
            StatCard(
                label = "مكررة متخطاة",
                value = skippedDuplicates,
                color = MaterialTheme.colorScheme.secondary,
                modifier = Modifier.weight(1f)
            )
            StatCard(
                label = "أخطاء",
                value = errors.size,
                color = if (errors.isEmpty()) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                modifier = Modifier.weight(1f)
            )
        }
        Spacer(modifier = Modifier.height(10.dp))
        HorizontalDivider()

        LazyColumn(modifier = Modifier.weight(1f)) {
            if (errors.isNotEmpty()) {
                item { SectionHeader("الأخطاء المكتشفة") }
                items(errors) { err ->
                    ListItem(
                        leadingContent = {
                            Icon(
                                imageVector = Icons.Filled.Error,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error
                            )
                        },
                        headlineContent = { Text("صف/فقرة ${err.rowNumber}") },
                        supportingContent = { Text(err.message) }
                    )
                }
            }
            if (valid.isNotEmpty()) {
                item { SectionHeader("معاينة التصنيف الذكي للأسئلة") }
                items(valid.take(30)) { parsed ->
                    val q = parsed.data
                    ListItem(
                        leadingContent = {
                            Icon(
                                imageVector = Icons.Filled.CheckCircle,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                        },
                        headlineContent = {
                            Text(
                                text = q.text,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        supportingContent = {
                            val optsInfo = if (q.options.isNotEmpty()) " • ${q.options.size} خيارات" else ""
                            val surahInfo = q.surahName?.let { " • سورة $it" }.orEmpty()
                            Text("فقرة ${q.sectionId} • ${q.questionType.labelAr} • ${q.category}$optsInfo$surahInfo")
                        }
                    )
                }
                if (valid.size > 30) {
                    item {
                        Text(
                            text = "و ${valid.size - 30} سؤالاً آخر...",
                            modifier = Modifier.padding(16.dp),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        HorizontalDivider()
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            OutlinedButton(
                onClick = onCancel,
                modifier = Modifier
                    .weight(1f)
                    .height(50.dp)
                    .testTag("cancel_import_button")
            ) {
                Text("إلغاء")
            }
            Button(
                onClick = onConfirm,
                enabled = valid.isNotEmpty(),
                modifier = Modifier
                    .weight(1f)
                    .height(50.dp)
                    .testTag("confirm_import_button")
            ) {
                Text("استيراد ${valid.size}")
            }
        }
    }
}

@Composable
private fun StatCard(
    label: String,
    value: Int,
    color: Color,
    modifier: Modifier = Modifier
) {
    Card(modifier = modifier) {
        Column(modifier = Modifier.padding(10.dp)) {
            Text(label, style = MaterialTheme.typography.bodySmall)
            Text(
                text = value.toString(),
                style = MaterialTheme.typography.headlineSmall,
                color = color
            )
        }
    }
}

@Composable
private fun SectionHeader(text: String) {
    Text(
        text = text,
        modifier = Modifier.padding(horizontal = 4.dp, vertical = 12.dp),
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary
    )
}

@Composable
private fun LoadingView(msg: String) {
    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        CircularProgressIndicator()
        Spacer(modifier = Modifier.height(16.dp))
        Text(msg, style = MaterialTheme.typography.bodyLarge)
    }
}

@Composable
private fun SuccessView(count: Int, assignedCount: Int) {
    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            imageVector = Icons.Filled.CheckCircle,
            contentDescription = null,
            modifier = Modifier.size(72.dp),
            tint = MaterialTheme.colorScheme.primary
        )
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = "تم استيراد $count سؤالاً بنجاح",
            style = MaterialTheme.typography.headlineSmall,
            textAlign = TextAlign.Center
        )
        if (assignedCount > 0) {
            Spacer(modifier = Modifier.height(8.dp))
            Surface(
                shape = MaterialTheme.shapes.small,
                color = MaterialTheme.colorScheme.secondaryContainer
            ) {
                Text(
                    text = "تم توزيع $assignedCount سؤال تلقائياً على الأيام",
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        }
    }
}

@Composable
private fun FailedView(message: String, onRetry: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            imageVector = Icons.Filled.Error,
            contentDescription = null,
            modifier = Modifier.size(64.dp),
            tint = MaterialTheme.colorScheme.error
        )
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = message,
            style = MaterialTheme.typography.bodyLarge,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(16.dp))
        Button(
            onClick = onRetry,
            modifier = Modifier
                .height(48.dp)
                .testTag("retry_import_button")
        ) {
            Text("حاول مرة أخرى")
        }
    }
}

private fun getDisplayName(context: Context, uri: Uri): String? {
    var name: String? = null
    context.contentResolver.query(uri, null, null, null, null)?.use { c ->
        if (c.moveToFirst()) {
            val idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (idx >= 0) name = c.getString(idx)
        }
    }
    return name
}
