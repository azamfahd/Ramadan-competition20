package com.example.presentation.screens.questions

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Quiz
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Unarchive
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.di.appViewModel
import com.example.domain.model.Question
import com.example.domain.model.QuestionType
import com.example.presentation.common.components.AppTopBar
import com.example.presentation.common.components.ConfirmDialog
import com.example.presentation.common.components.EmptyState
import com.example.presentation.common.components.LoadingIndicator
import com.example.presentation.common.components.ScreenHelpIconButton

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuestionsListScreen(
    onBackClick: (() -> Unit)? = null,
    onAddClick: () -> Unit,
    onEditClick: (Int) -> Unit,
    onImportClick: () -> Unit,
    onPlannerClick: (() -> Unit)? = null,
    viewModel: QuestionsListViewModel = appViewModel {
        QuestionsListViewModel(
            getQuestions = it.useCases.getQuestions,
            getSections = it.useCases.getSections,
            getAxes = it.useCases.getAxes,
            deleteQuestion = it.useCases.deleteQuestion,
            questionRepository = it.repositories.questionRepository,
            auditRepository = it.repositories.auditRepository
        )
    }
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    var pendingDelete by remember { mutableStateOf<Question?>(null) }

    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            when (event) {
                is QuestionsListEvent.Error -> snackbarHostState.showSnackbar(event.message)
                is QuestionsListEvent.Deleted -> snackbarHostState.showSnackbar("تم حذف السؤال")
                is QuestionsListEvent.Info -> snackbarHostState.showSnackbar(event.message)
            }
        }
    }

    Scaffold(
        topBar = {
            AppTopBar(
                title = "بنك الأسئلة (${state.filteredQuestions.size})",
                onBack = onBackClick,
                actions = {
                    if (onPlannerClick != null) {
                        IconButton(
                            onClick = onPlannerClick,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("open_planner_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.CalendarMonth,
                                contentDescription = "مخطط الأيام"
                            )
                        }
                    }
                    IconButton(
                        onClick = onImportClick,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("import_questions_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.UploadFile,
                            contentDescription = "استيراد ذكي للأسئلة"
                        )
                    }
                    ScreenHelpIconButton(
                        title = "دليل بنك الأسئلة حسب الفقرات",
                        description = "تُوزع الأسئلة في البنك حسب الفقرة ونوع السؤال لتظهر تلقائياً في الجلسة:",
                        bullets = listOf(
                            "الفقرة 1 (الجماعية): 10 أسئلة (سؤالان لكل محور: إسلاميات، حرف، منوعات، تاريخ، اليمن).",
                            "الفقرة 2 (الفردية): 4 أنواع لكل متسابق (حرف، 3 اختيارات، أمثال، قرآن) بإجمالي 56 سؤالاً أو شفهياً.",
                            "الفقرة 3 (التخمين): سؤال تخمين لكل فريق.",
                            "الفقرة 4 (تبادل الدور): أسئلة من 4 اختيارات في إسلاميات وتاريخ ومنوعات.",
                            "الفقرة 5 (صح/خطأ): 5 عبارات يومياً • الفقرة 6 (الترتيب): 10 عناصر • الفقرات 7–9: مشترك، قرآني، مفتوح."
                        ),
                        testTag = "questions_help_button"
                    )
                }
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = onAddClick,
                icon = { Icon(Icons.Filled.Add, contentDescription = null) },
                text = { Text("سؤال جديد") },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.testTag("add_question_fab")
            )
        }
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
            ) {
                OutlinedTextField(
                    value = state.searchQuery,
                    onValueChange = viewModel::setQuery,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp)
                        .testTag("questions_search_input"),
                    placeholder = { Text("بحث في النص، الإجابة، التصنيف أو السورة...") },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    trailingIcon = {
                        if (state.searchQuery.isNotEmpty()) {
                            IconButton(
                                onClick = { viewModel.setQuery("") },
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) {
                                Icon(Icons.Filled.Clear, contentDescription = "مسح البحث")
                            }
                        }
                    },
                    singleLine = true
                )

                // Dropdown Filters: Section & Question Type + Archive Toggle
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    var sectionMenuExpanded by remember { mutableStateOf(false) }
                    val secLabel = state.selectedSectionId?.let { id ->
                        val name = state.sections.firstOrNull { it.id == id }?.name ?: "فقرة $id"
                        "$id. $name"
                    } ?: "كل الفقرات"
                    ExposedDropdownMenuBox(
                        expanded = sectionMenuExpanded,
                        onExpandedChange = { sectionMenuExpanded = !sectionMenuExpanded },
                        modifier = Modifier.weight(1f)
                    ) {
                        OutlinedTextField(
                            value = secLabel,
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("الفقرة") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = sectionMenuExpanded) },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                                .testTag("filter_section_dropdown")
                        )
                        ExposedDropdownMenu(
                            expanded = sectionMenuExpanded,
                            onDismissRequest = { sectionMenuExpanded = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text("الكل") },
                                onClick = {
                                    viewModel.setSection(null)
                                    sectionMenuExpanded = false
                                }
                            )
                            state.sections.forEach { sec ->
                                DropdownMenuItem(
                                    text = { Text("${sec.id}. ${sec.name}") },
                                    onClick = {
                                        viewModel.setSection(sec.id)
                                        sectionMenuExpanded = false
                                    }
                                )
                            }
                        }
                    }

                    var typeMenuExpanded by remember { mutableStateOf(false) }
                    ExposedDropdownMenuBox(
                        expanded = typeMenuExpanded,
                        onExpandedChange = { typeMenuExpanded = !typeMenuExpanded },
                        modifier = Modifier.weight(1f)
                    ) {
                        OutlinedTextField(
                            value = state.selectedType?.labelAr ?: "كل الأنواع",
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("النوع") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = typeMenuExpanded) },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                                .testTag("filter_type_dropdown")
                        )
                        ExposedDropdownMenu(
                            expanded = typeMenuExpanded,
                            onDismissRequest = { typeMenuExpanded = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text("كل الأنواع") },
                                onClick = {
                                    viewModel.setType(null)
                                    typeMenuExpanded = false
                                }
                            )
                            QuestionType.entries.forEach { qType ->
                                DropdownMenuItem(
                                    text = { Text(qType.labelAr) },
                                    onClick = {
                                        viewModel.setType(qType)
                                        typeMenuExpanded = false
                                    }
                                )
                            }
                        }
                    }

                    FilterChip(
                        selected = state.showArchived,
                        onClick = viewModel::toggleShowArchived,
                        label = { Text("مؤرشف") }
                    )
                }

                // المحاور تظهر فقط عند اختيار الفقرة الأولى
                if (state.selectedSectionId == 1 && state.axes.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 16.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = state.selectedAxisId == null,
                            onClick = { viewModel.setAxis(null) },
                            label = { Text("كل المحاور") },
                            modifier = Modifier.testTag("filter_axis_all")
                        )
                        state.axes.forEach { ax ->
                            FilterChip(
                                selected = state.selectedAxisId == ax.id,
                                onClick = { viewModel.setAxis(ax.id) },
                                label = { Text(ax.name) },
                                modifier = Modifier.testTag("filter_axis_${ax.id}")
                            )
                        }
                    }
                }

                HorizontalDivider(modifier = Modifier.padding(top = 6.dp))

                when {
                    state.isLoading -> LoadingIndicator()
                    state.filteredQuestions.isEmpty() -> EmptyState(
                        icon = Icons.Filled.Quiz,
                        title = "لا توجد أسئلة مطابقة",
                        subtitle = "أضف سؤالاً جديداً أو استخدم الاستيراد الذكي (CSV / JSON / Excel / نص)"
                    )
                    else -> LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(
                            start = 16.dp,
                            end = 16.dp,
                            top = 12.dp,
                            bottom = 96.dp
                        ),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(state.filteredQuestions, key = { it.id }) { q ->
                            QuestionRowCard(
                                question = q,
                                sectionName = state.sections.firstOrNull { it.id == q.sectionId }?.name
                                    ?: "فقرة ${q.sectionId}",
                                axisName = if (q.sectionId == 1) {
                                    state.axes.firstOrNull { it.id == q.axisId }?.name
                                } else {
                                    null
                                },
                                onClick = { onEditClick(q.id) },
                                onToggleArchive = { viewModel.toggleArchive(q) },
                                onDelete = { pendingDelete = q }
                            )
                        }
                    }
                }
            }
        }
    }

    pendingDelete?.let { q ->
        ConfirmDialog(
            title = "حذف سؤال",
            message = if (q.isUsed) {
                "هذا السؤال مُستخدم مسبقاً. هل تريد حذفه نهائياً أم يفضل أرشفته؟"
            } else {
                "هل تريد حذف هذا السؤال؟ لا يمكن التراجع عن الحذف."
            },
            confirmText = "حذف",
            isDestructive = true,
            onConfirm = {
                viewModel.delete(q.id)
                pendingDelete = null
            },
            onDismiss = { pendingDelete = null }
        )
    }
}

@Composable
private fun QuestionRowCard(
    question: Question,
    sectionName: String,
    axisName: String?,
    onClick: () -> Unit,
    onToggleArchive: () -> Unit,
    onDelete: () -> Unit
) {
    Card(
        onClick = onClick,
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(
            containerColor = if (question.isArchived) {
                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
            } else {
                MaterialTheme.colorScheme.surface
            }
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("question_card_${question.id}")
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Surface(
                        shape = MaterialTheme.shapes.small,
                        color = MaterialTheme.colorScheme.primaryContainer
                    ) {
                        val subtitle = buildString {
                            append("${question.sectionId}. $sectionName")
                            if (!axisName.isNullOrBlank()) append(" • $axisName")
                        }
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                    Surface(
                        shape = MaterialTheme.shapes.small,
                        color = MaterialTheme.colorScheme.secondaryContainer
                    ) {
                        val typeLabel = if (question.questionType == QuestionType.QURAN) {
                            if (question.sectionId == 8) "قرآني (جماعي)" else "قرآني (فردي)"
                        } else {
                            question.questionType.labelAr
                        }
                        Text(
                            text = typeLabel,
                            style = MaterialTheme.typography.labelSmall,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp)
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onToggleArchive,
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Icon(
                            imageVector = if (question.isArchived) Icons.Filled.Unarchive else Icons.Filled.Archive,
                            contentDescription = if (question.isArchived) "استعادة" else "أرشفة",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    IconButton(
                        onClick = onClick,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("edit_question_button_${question.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Edit,
                            contentDescription = "تعديل السؤال",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                    IconButton(
                        onClick = onDelete,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("delete_question_button_${question.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Delete,
                            contentDescription = "حذف السؤال",
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = question.text,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            if (question.options.isNotEmpty()) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "الاختيارات: ${question.options.joinToString(" | ")}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (!question.surahName.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "سورة ${question.surahName}" +
                        if (!question.ayahNumber.isNullOrBlank()) " • آية ${question.ayahNumber}" else "",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.secondary
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "الإجابة: ${question.answer}",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.primary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "${question.category} • ${question.points} نقطة • ${difficultyLabel(question.difficulty)}" +
                    if (question.isUsed) " • مستخدم" else "",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

private fun difficultyLabel(difficulty: Int): String = when (difficulty) {
    1 -> "سهل"
    2 -> "متوسط"
    3 -> "صعب"
    else -> "—"
}
