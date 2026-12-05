package com.example.presentation.screens.questions

import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.di.appViewModel
import com.example.presentation.common.components.AppTopBar
import com.example.presentation.common.components.LoadingIndicator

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
            addAxis = it.useCases.addAxis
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
                onBack = onBackClick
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
                        .widthIn(max = 640.dp)
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("الفقرات المستهدفة (يمكن اختيار أكثر من فقرة)", style = MaterialTheme.typography.titleMedium)
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            val sectionIds = if (state.sections.isNotEmpty()) {
                                state.sections.map { it.id to "${it.id}. ${it.name}" }
                            } else {
                                (1..9).map { it to "فقرة $it" }
                            }
                            sectionIds.forEach { (id, label) ->
                                FilterChip(
                                    selected = id in state.selectedSectionIds,
                                    onClick = { viewModel.toggleSectionSelection(id) },
                                    label = { Text(label) },
                                    modifier = Modifier.testTag("question_section_chip_$id")
                                )
                            }
                        }
                    }

                    // المحور اختياري ويظهر فقط عند اختيار الفقرة الأولى وضمن المحددات
                    if (1 in state.selectedSectionIds) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("المحور (اختياري للفقرة 1)", style = MaterialTheme.typography.titleMedium)
                            if (state.axes.isNotEmpty()) {
                                Row(
                                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    state.axes.forEach { ax ->
                                        FilterChip(
                                            selected = state.axisId == ax.id,
                                            onClick = { viewModel.onAxisChange(ax.id) },
                                            label = { Text(ax.name) },
                                            modifier = Modifier.testTag("question_axis_chip_${ax.id}")
                                        )
                                    }
                                }
                            }
                            OutlinedTextField(
                                value = state.axisName,
                                onValueChange = viewModel::onAxisNameChange,
                                label = { Text("أو اكتب محوراً جديداً") },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("question_new_axis_input"),
                                singleLine = true
                            )
                        }
                    }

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

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("الصعوبة", style = MaterialTheme.typography.titleMedium)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(1 to "سهل", 2 to "متوسط", 3 to "صعب").forEach { (level, label) ->
                                FilterChip(
                                    selected = state.difficulty == level,
                                    onClick = { viewModel.onDifficultyChange(level) },
                                    label = { Text(label) },
                                    modifier = Modifier.testTag("question_difficulty_chip_$level")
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
                            .fillMaxWidth()
                            .testTag("question_points_input")
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    Button(
                        onClick = viewModel::save,
                        enabled = !state.isSaving,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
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
                }
            }
        }
    }
}
