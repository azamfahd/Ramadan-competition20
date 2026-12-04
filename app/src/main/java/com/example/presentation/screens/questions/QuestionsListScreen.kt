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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Quiz
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import com.example.presentation.common.components.AppTopBar
import com.example.presentation.common.components.ConfirmDialog
import com.example.presentation.common.components.EmptyState
import com.example.presentation.common.components.LoadingIndicator

@Composable
fun QuestionsListScreen(
    onBackClick: (() -> Unit)? = null,
    onAddClick: () -> Unit,
    onEditClick: (Int) -> Unit,
    onImportClick: () -> Unit,
    viewModel: QuestionsListViewModel = appViewModel {
        QuestionsListViewModel(
            getQuestions = it.useCases.getQuestions,
            getSections = it.useCases.getSections,
            getAxes = it.useCases.getAxes,
            deleteQuestion = it.useCases.deleteQuestion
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
            }
        }
    }

    Scaffold(
        topBar = {
            AppTopBar(
                title = "بنك الأسئلة (${state.filteredQuestions.size})",
                onBack = onBackClick,
                actions = {
                    IconButton(
                        onClick = onImportClick,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("import_questions_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.UploadFile,
                            contentDescription = "استيراد أسئلة CSV أو JSON"
                        )
                    }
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
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                        .testTag("questions_search_input"),
                    placeholder = { Text("بحث في نص السؤال أو الإجابة...") },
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

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = state.selectedSectionId == null,
                        onClick = { viewModel.setSection(null) },
                        label = { Text("الكل") },
                        modifier = Modifier.testTag("filter_section_all")
                    )
                    state.sections.forEach { sec ->
                        FilterChip(
                            selected = state.selectedSectionId == sec.id,
                            onClick = { viewModel.setSection(sec.id) },
                            label = { Text("${sec.id}. ${sec.name}") },
                            modifier = Modifier.testTag("filter_section_${sec.id}")
                        )
                    }
                }

                // المحاور تظهر فقط للفقرة الأولى (الجماعية)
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
                        subtitle = "أضف سؤالاً جديداً أو استورد الأسئلة من ملف CSV أو JSON"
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
            message = "هل تريد حذف هذا السؤال؟ لا يمكن التراجع عن الحذف.",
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
    onDelete: () -> Unit
) {
    Card(
        onClick = onClick,
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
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
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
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
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "الإجابة: ${question.answer}",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.primary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "${question.points} نقطة • الصعوبة: ${difficultyLabel(question.difficulty)}",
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
