package com.example.presentation.screens.questions

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Quiz
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.di.appViewModel
import com.example.domain.model.QuestionCategories
import com.example.domain.model.QuestionType
import com.example.presentation.common.components.AppTopBar
import com.example.presentation.common.components.LoadingIndicator
import com.example.presentation.common.components.ScreenGuideCard
import com.example.presentation.common.components.ScreenHelpIconButton

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddEditQuestionScreen(
    questionId: Int?,
    onBackClick: () -> Unit,
    onSaved: () -> Unit,
    viewModel: AddEditQuestionViewModel = appViewModel {
        AddEditQuestionViewModel(
            questionId = questionId,
            getQuestion = it.useCases.getQuestion,
            getAxes = it.useCases.getAxes,
            getSections = it.useCases.getSections,
            addQuestion = it.useCases.addQuestion,
            updateQuestion = it.useCases.updateQuestion,
            addAxis = it.useCases.addAxis,
            getQuestions = it.useCases.getQuestions,
            auditRepository = it.repositories.auditRepository,
            plannerRepository = it.repositories.plannerRepository,
            getDays = it.useCases.getDays
        )
    }
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            when (event) {
                is QuestionFormEvent.Saved -> onSaved()
                is QuestionFormEvent.Error -> snackbarHostState.showSnackbar(event.message)
            }
        }
    }

    Scaffold(
        topBar = {
            AppTopBar(
                title = if (state.isEditMode) "تعديل سؤال" else "سؤال جديد",
                onBack = onBackClick,
                actions = {
                    ScreenHelpIconButton(
                        title = "إضافة سؤال متوافق مع الفقرات",
                        description = "اختر الفقرة المستهدفة ونوع السؤال المناسب لتظهر الحقول المطلوبة تلقائياً:",
                        bullets = listOf(
                            "الفقرة 1: حدد أحد المحاور الخمسة (إسلاميات، حرف، منوعات، تاريخ، اليمن).",
                            "الفقرة 2: اختر (يبدأ بحرف) أو (اختيارات 3 خيارات) أو (أمثال مباشر) أو (قرآني).",
                            "الفقرة 4: اختر (اختيارات من متعدد) بـ 4 اختيارات لفقرات إسلاميات وتاريخ ومنوعات.",
                            "الفقرة 5: اختر (صح أم خطأ) • الفقرة 6: (ترتيب) • الفقرة 8: (قرآني)."
                        ),
                        testTag = "add_edit_question_help_button"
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
            if (state.isLoading) {
                LoadingIndicator()
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 680.dp)
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    val primarySecId = state.selectedSectionIds.minOrNull() ?: 1
                    val selectedSectionObj = state.sections.firstOrNull { it.id == primarySecId }
                    if (selectedSectionObj != null) {
                        ScreenGuideCard(
                            title = "متطلبات الفقرة $primarySecId: ${selectedSectionObj.name}",
                            summary = selectedSectionObj.requirementsText.ifBlank { selectedSectionObj.description },
                            bullets = listOfNotNull(
                                selectedSectionObj.guideText.takeIf { it.isNotBlank() }
                            )
                        )
                    }

                    // --- Card 1: Classification & Section Dropdowns ---
                    Card(
                        shape = MaterialTheme.shapes.large,
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Filled.Quiz, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Text("تصنيف السؤال والفقرة", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            }

                            // 1) Section Multi-Select Dropdown (replaces scrolling bar)
                            val sectionItems = if (state.sections.isNotEmpty()) {
                                state.sections.map { it.id to "${it.id}. ${it.name}" }
                            } else {
                                (1..9).map { it to "فقرة $it" }
                            }
                            val selectedSectionSummary = sectionItems
                                .filter { it.first in state.selectedSectionIds }
                                .joinToString(" • ") { it.second }
                                .ifBlank { "اختر الفقرة" }

                            var sectionsMenuExpanded by remember { mutableStateOf(false) }
                            ExposedDropdownMenuBox(
                                expanded = sectionsMenuExpanded,
                                onExpandedChange = { sectionsMenuExpanded = !sectionsMenuExpanded }
                            ) {
                                OutlinedTextField(
                                    value = selectedSectionSummary,
                                    onValueChange = {},
                                    readOnly = true,
                                    label = {
                                        Text(if (state.isEditMode) "الفقرة المستهدفة" else "الفقرات / المجموعات المستهدفة")
                                    },
                                    trailingIcon = {
                                        ExposedDropdownMenuDefaults.TrailingIcon(expanded = sectionsMenuExpanded)
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                                        .testTag("question_sections_dropdown")
                                )
                                ExposedDropdownMenu(
                                    expanded = sectionsMenuExpanded,
                                    onDismissRequest = { sectionsMenuExpanded = false }
                                ) {
                                    sectionItems.forEach { (secId, label) ->
                                        val isChecked = secId in state.selectedSectionIds
                                        DropdownMenuItem(
                                            text = {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                                ) {
                                                    if (!state.isEditMode) {
                                                        Checkbox(
                                                            checked = isChecked,
                                                            onCheckedChange = null
                                                        )
                                                    } else {
                                                        RadioButton(
                                                            selected = isChecked,
                                                            onClick = null
                                                        )
                                                    }
                                                    Text(label)
                                                }
                                            },
                                            onClick = {
                                                viewModel.toggleSectionSelection(secId)
                                                if (state.isEditMode) sectionsMenuExpanded = false
                                            },
                                            modifier = Modifier.testTag("question_section_item_$secId")
                                        )
                                    }
                                }
                            }

                            // 2) Question Type & Category Dropdowns side by side / stacked
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                // Type Dropdown
                                var typeMenuExpanded by remember { mutableStateOf(false) }
                                ExposedDropdownMenuBox(
                                    expanded = typeMenuExpanded,
                                    onExpandedChange = { typeMenuExpanded = !typeMenuExpanded },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    OutlinedTextField(
                                        value = state.questionType.labelAr,
                                        onValueChange = {},
                                        readOnly = true,
                                        label = { Text("نوع السؤال") },
                                        trailingIcon = {
                                            ExposedDropdownMenuDefaults.TrailingIcon(expanded = typeMenuExpanded)
                                        },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                                            .testTag("question_type_dropdown")
                                    )
                                    ExposedDropdownMenu(
                                        expanded = typeMenuExpanded,
                                        onDismissRequest = { typeMenuExpanded = false }
                                    ) {
                                        QuestionType.entries.forEach { qType ->
                                            DropdownMenuItem(
                                                text = { Text(qType.labelAr) },
                                                onClick = {
                                                    viewModel.onQuestionTypeChange(qType)
                                                    typeMenuExpanded = false
                                                },
                                                modifier = Modifier.testTag("question_type_item_${qType.name}")
                                            )
                                        }
                                    }
                                }

                                // Category Dropdown
                                var catMenuExpanded by remember { mutableStateOf(false) }
                                ExposedDropdownMenuBox(
                                    expanded = catMenuExpanded,
                                    onExpandedChange = { catMenuExpanded = !catMenuExpanded },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    OutlinedTextField(
                                        value = state.category,
                                        onValueChange = {},
                                        readOnly = true,
                                        label = { Text("التصنيف") },
                                        trailingIcon = {
                                            ExposedDropdownMenuDefaults.TrailingIcon(expanded = catMenuExpanded)
                                        },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                                            .testTag("question_category_dropdown")
                                    )
                                    ExposedDropdownMenu(
                                        expanded = catMenuExpanded,
                                        onDismissRequest = { catMenuExpanded = false }
                                    ) {
                                        QuestionCategories.defaults.forEach { cat ->
                                            DropdownMenuItem(
                                                text = { Text(cat) },
                                                onClick = {
                                                    viewModel.onCategoryChange(cat)
                                                    catMenuExpanded = false
                                                }
                                            )
                                        }
                                    }
                                }
                            }

                            // 2.5) Target Day(s) Assignment Dropdown (Bank vs Specific Day 1..30)
                            val daySummary = if (state.selectedDayIds.isEmpty()) {
                                "بنك الأسئلة فقط (غير مرتبط بيوم محدد)"
                            } else {
                                "الأيام: " + state.selectedDayIds.sorted().joinToString("، ")
                            }
                            var daysMenuExpanded by remember { mutableStateOf(false) }
                            ExposedDropdownMenuBox(
                                expanded = daysMenuExpanded,
                                onExpandedChange = { daysMenuExpanded = !daysMenuExpanded }
                            ) {
                                OutlinedTextField(
                                    value = daySummary,
                                    onValueChange = {},
                                    readOnly = true,
                                    label = { Text("مكان الحفظ / اليوم المستهدف") },
                                    trailingIcon = {
                                        ExposedDropdownMenuDefaults.TrailingIcon(expanded = daysMenuExpanded)
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                                        .testTag("question_days_dropdown")
                                )
                                ExposedDropdownMenu(
                                    expanded = daysMenuExpanded,
                                    onDismissRequest = { daysMenuExpanded = false }
                                ) {
                                    DropdownMenuItem(
                                        text = { Text("بنك الأسئلة فقط (مسح تحديد الأيام)") },
                                        onClick = {
                                            viewModel.clearTargetDays()
                                            daysMenuExpanded = false
                                        },
                                        modifier = Modifier.testTag("question_day_bank_only")
                                    )
                                    (1..30).forEach { dayNum ->
                                        val isChecked = dayNum in state.selectedDayIds
                                        DropdownMenuItem(
                                            text = {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                                ) {
                                                    Checkbox(checked = isChecked, onCheckedChange = null)
                                                    Text("اليوم $dayNum")
                                                }
                                            },
                                            onClick = { viewModel.toggleTargetDay(dayNum) },
                                            modifier = Modifier.testTag("question_day_item_$dayNum")
                                        )
                                    }
                                }
                            }
                            if (state.selectedDayIds.isNotEmpty()) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Checkbox(
                                        checked = state.assignAsReserve,
                                        onCheckedChange = viewModel::onAssignAsReserveChange,
                                        modifier = Modifier.testTag("question_reserve_checkbox")
                                    )
                                    Text("تخصيص كسؤال احتياطي في الأيام المحددة", style = MaterialTheme.typography.bodyMedium)
                                }
                            }

                            // 3) Axis Dropdown when Section 1 is selected
                            if (1 in state.selectedSectionIds) {
                                var axisMenuExpanded by remember { mutableStateOf(false) }
                                val selectedAxisLabel = state.axes.firstOrNull { it.id == state.axisId }?.name
                                    ?: if (state.axisName.isNotBlank()) "محور جديد: ${state.axisName}" else "بدون محور محدد"

                                ExposedDropdownMenuBox(
                                    expanded = axisMenuExpanded,
                                    onExpandedChange = { axisMenuExpanded = !axisMenuExpanded }
                                ) {
                                    OutlinedTextField(
                                        value = selectedAxisLabel,
                                        onValueChange = {},
                                        readOnly = true,
                                        label = { Text("المحور (للفقرة الأولى)") },
                                        trailingIcon = {
                                            ExposedDropdownMenuDefaults.TrailingIcon(expanded = axisMenuExpanded)
                                        },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                                            .testTag("question_axis_dropdown")
                                    )
                                    ExposedDropdownMenu(
                                        expanded = axisMenuExpanded,
                                        onDismissRequest = { axisMenuExpanded = false }
                                    ) {
                                        DropdownMenuItem(
                                            text = { Text("بدون محور") },
                                            onClick = {
                                                viewModel.onAxisChange(null)
                                                axisMenuExpanded = false
                                            }
                                        )
                                        state.axes.forEach { ax ->
                                            DropdownMenuItem(
                                                text = { Text(ax.name) },
                                                onClick = {
                                                    viewModel.onAxisChange(ax.id)
                                                    axisMenuExpanded = false
                                                }
                                            )
                                        }
                                    }
                                }
                                OutlinedTextField(
                                    value = state.axisName,
                                    onValueChange = viewModel::onAxisNameChange,
                                    label = { Text("أو أضف محوراً جديداً") },
                                    singleLine = true,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("question_new_axis_input")
                                )
                            }
                        }
                    }

                    // --- Card 2: Question Text & Duplicate Guard ---
                    Card(
                        shape = MaterialTheme.shapes.large,
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            OutlinedTextField(
                                value = state.text,
                                onValueChange = viewModel::onTextChange,
                                label = { Text("نص السؤال *") },
                                isError = state.textError != null,
                                supportingText = state.textError?.let { err -> { Text(err) } },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 110.dp)
                                    .testTag("question_text_input")
                            )

                            state.duplicateWarning?.let { warning ->
                                Surface(
                                    shape = MaterialTheme.shapes.small,
                                    color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.6f),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(Icons.Filled.Warning, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                                        Text(
                                            text = warning,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onErrorContainer
                                        )
                                    }
                                }
                            }

                            // --- Dynamic Section per QuestionType ---
                            when (state.questionType) {
                                QuestionType.MCQ -> {
                                    Text(
                                        text = "الاختيارات (حدّد الإجابة الصحيحة واكتب الاختيارات الخاطئة بحرية — حتى 6 اختيارات)",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                    state.optionsError?.let { err ->
                                        Text(
                                            text = err,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.error
                                        )
                                    }
                                    state.options.forEachIndexed { idx, optValue ->
                                        val label = if (idx < 2) "الاختيار ${idx + 1} *" else "الاختيار ${idx + 1}"
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            RadioButton(
                                                selected = state.correctOptionIndex == idx,
                                                onClick = { viewModel.onCorrectOptionIndexChange(idx) },
                                                modifier = Modifier.testTag("question_mcq_radio_$idx")
                                            )
                                            OutlinedTextField(
                                                value = optValue,
                                                onValueChange = { viewModel.onOptionChange(idx, it) },
                                                label = { Text(label) },
                                                singleLine = true,
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .testTag("question_mcq_option_$idx")
                                            )
                                            if (state.options.size > 2) {
                                                IconButton(
                                                    onClick = { viewModel.removeMcqOption(idx) },
                                                    modifier = Modifier
                                                        .minimumInteractiveComponentSize()
                                                        .testTag("question_mcq_remove_$idx")
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Filled.Delete,
                                                        contentDescription = "حذف الاختيار ${idx + 1}",
                                                        tint = MaterialTheme.colorScheme.error
                                                    )
                                                }
                                            }
                                        }
                                    }
                                    if (state.options.size < 6) {
                                        OutlinedButton(
                                            onClick = viewModel::addMcqOption,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(48.dp)
                                                .testTag("question_mcq_add_option")
                                        ) {
                                            Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(Modifier.size(6.dp))
                                            Text("إضافة خيار إضافي (${state.options.size}/6)")
                                        }
                                    }
                                }

                                QuestionType.TRUE_FALSE -> {
                                    Text("الإجابة الصحيحة (صح أم خطأ):", style = MaterialTheme.typography.titleSmall)
                                    Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                                        listOf(0 to "صح", 1 to "خطأ").forEach { (idx, label) ->
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                RadioButton(
                                                    selected = state.correctOptionIndex == idx,
                                                    onClick = { viewModel.onCorrectOptionIndexChange(idx) },
                                                    modifier = Modifier.testTag("question_tf_radio_$idx")
                                                )
                                                Text(label, style = MaterialTheme.typography.bodyLarge)
                                            }
                                        }
                                    }
                                }

                                QuestionType.QURAN -> {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        OutlinedTextField(
                                            value = state.surahName,
                                            onValueChange = viewModel::onSurahNameChange,
                                            label = { Text("اسم السورة") },
                                            leadingIcon = { Icon(Icons.Filled.MenuBook, contentDescription = null) },
                                            singleLine = true,
                                            modifier = Modifier
                                                .weight(2f)
                                                .testTag("question_surah_input")
                                        )
                                        OutlinedTextField(
                                            value = state.ayahNumber,
                                            onValueChange = viewModel::onAyahNumberChange,
                                            label = { Text("رقم الآية") },
                                            singleLine = true,
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                            modifier = Modifier
                                                .weight(1f)
                                                .testTag("question_ayah_input")
                                        )
                                    }
                                    OutlinedTextField(
                                        value = state.answer,
                                        onValueChange = viewModel::onAnswerChange,
                                        label = { Text("نص الآية / الإجابة المرجعية *") },
                                        isError = state.answerError != null,
                                        supportingText = state.answerError?.let { err -> { Text(err) } },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("question_answer_input")
                                    )
                                }

                                QuestionType.LETTER -> {
                                    OutlinedTextField(
                                        value = state.requiredLetter,
                                        onValueChange = viewModel::onRequiredLetterChange,
                                        label = { Text("الحرف المطلوب (مثال: م)") },
                                        singleLine = true,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("question_letter_input")
                                    )
                                    OutlinedTextField(
                                        value = state.answer,
                                        onValueChange = viewModel::onAnswerChange,
                                        label = { Text("الإجابة الصحيحة *") },
                                        isError = state.answerError != null,
                                        supportingText = state.answerError?.let { err -> { Text(err) } },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("question_answer_input")
                                    )
                                }

                                else -> {
                                    OutlinedTextField(
                                        value = state.answer,
                                        onValueChange = viewModel::onAnswerChange,
                                        label = { Text("الإجابة الصحيحة *") },
                                        isError = state.answerError != null,
                                        supportingText = state.answerError?.let { err -> { Text(err) } },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("question_answer_input")
                                    )
                                }
                            }
                        }
                    }

                    // --- Card 3: Difficulty, Points & Enrichment ---
                    Card(
                        shape = MaterialTheme.shapes.large,
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                // Difficulty Dropdown
                                val difficulties = listOf(1 to "سهل", 2 to "متوسط", 3 to "صعب")
                                var diffExpanded by remember { mutableStateOf(false) }
                                ExposedDropdownMenuBox(
                                    expanded = diffExpanded,
                                    onExpandedChange = { diffExpanded = !diffExpanded },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    OutlinedTextField(
                                        value = difficulties.firstOrNull { it.first == state.difficulty }?.second ?: "سهل",
                                        onValueChange = {},
                                        readOnly = true,
                                        label = { Text("الصعوبة") },
                                        trailingIcon = { Icon(Icons.Filled.ArrowDropDown, contentDescription = null) },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                                            .testTag("question_difficulty_dropdown")
                                    )
                                    ExposedDropdownMenu(
                                        expanded = diffExpanded,
                                        onDismissRequest = { diffExpanded = false }
                                    ) {
                                        difficulties.forEach { (lvl, lbl) ->
                                            DropdownMenuItem(
                                                text = { Text(lbl) },
                                                onClick = {
                                                    viewModel.onDifficultyChange(lvl)
                                                    diffExpanded = false
                                                }
                                            )
                                        }
                                    }
                                }

                                OutlinedTextField(
                                    value = state.pointsText,
                                    onValueChange = viewModel::onPointsChange,
                                    label = { Text("النقاط") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    singleLine = true,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("question_points_input")
                                )
                            }

                            OutlinedTextField(
                                value = state.explanation,
                                onValueChange = viewModel::onExplanationChange,
                                label = { Text("شرح / معيار تصحيح (اختياري)") },
                                modifier = Modifier.fillMaxWidth()
                            )

                            OutlinedTextField(
                                value = state.sourceReference,
                                onValueChange = viewModel::onSourceReferenceChange,
                                label = { Text("المصدر أو المرجع (اختياري)") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }

                    Button(
                        onClick = viewModel::save,
                        enabled = !state.isSaving,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                            .testTag("save_question_button"),
                        shape = MaterialTheme.shapes.medium
                    ) {
                        if (state.isSaving) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(22.dp),
                                color = MaterialTheme.colorScheme.onPrimary,
                                strokeWidth = 2.dp
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Filled.Save,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.size(8.dp))
                            Text(
                                text = if (state.isEditMode) "حفظ التغييرات" else "إضافة السؤال",
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                }
            }
        }
    }
}
