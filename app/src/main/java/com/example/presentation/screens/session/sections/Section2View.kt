package com.example.presentation.screens.session.sections

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.domain.model.Contestant
import com.example.domain.model.Question
import com.example.domain.model.QuestionType
import com.example.presentation.screens.session.S2Step
import com.example.presentation.screens.session.Section2State
import com.example.presentation.theme.ErrorCrimson
import com.example.presentation.theme.SuccessGreen

@Composable
fun Section2View(
    state: Section2State,
    isBusy: Boolean,
    onPickContestant: (Contestant) -> Unit,
    onPickQuestion: (Question) -> Unit,
    onSubmitAnswer: (Boolean) -> Unit,
    onCancel: () -> Unit,
    onFinish: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .widthIn(max = 720.dp)
            .padding(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "الفقرة 2 — فردية",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.primary
            )
            Surface(
                shape = MaterialTheme.shapes.small,
                color = MaterialTheme.colorScheme.secondaryContainer
            ) {
                Text(
                    text = "متبقٍ: ${state.remaining.size} / ${state.allContestants.size}",
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
        }
        Spacer(modifier = Modifier.height(12.dp))

        when (state.step) {
            S2Step.PICK_CONTESTANT -> {
                Text("اختر متسابقاً (بدون تكرار):", style = MaterialTheme.typography.titleMedium)
                Spacer(modifier = Modifier.height(8.dp))
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(state.remaining, key = { it.id }) { c ->
                        Card(
                            onClick = { onPickContestant(c) },
                            shape = MaterialTheme.shapes.medium,
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("s2_pick_contestant_${c.id}")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "${c.displayNumber}. ${c.name}",
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Text(
                                    text = "${c.totalPoints} نقطة",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
                if (state.remaining.isEmpty()) {
                    Spacer(modifier = Modifier.height(12.dp))
                    Button(
                        onClick = onFinish,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("s2_finish_button")
                    ) {
                        Text("إنهاء الفقرة ← التالية")
                    }
                }
            }

            S2Step.PICK_QUESTION -> {
                val contestant = state.currentContestant ?: return@Column
                var filterMode by remember { mutableIntStateOf(0) } // 0: الكل, 1: فردية (ف2), 2: قرآني فردي
                val displayedQuestions = when (filterMode) {
                    1 -> state.availableQuestions.filter { it.sectionId == 2 }
                    2 -> state.availableQuestions.filter { it.questionType == QuestionType.QURAN }
                    else -> state.availableQuestions
                }

                Text(
                    text = "المتسابق: ${contestant.displayNumber}. ${contestant.name}",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = filterMode == 0,
                        onClick = { filterMode = 0 },
                        label = { Text("الكل") },
                        modifier = Modifier.testTag("s2_filter_all")
                    )
                    FilterChip(
                        selected = filterMode == 1,
                        onClick = { filterMode = 1 },
                        label = { Text("الفقرة 2") },
                        modifier = Modifier.testTag("s2_filter_sec2")
                    )
                    FilterChip(
                        selected = filterMode == 2,
                        onClick = { filterMode = 2 },
                        label = { Text("قرآني فردي") },
                        leadingIcon = { Icon(Icons.Filled.MenuBook, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        modifier = Modifier.testTag("s2_filter_quran")
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))

                if (displayedQuestions.isEmpty()) {
                    BoxMessage("لا توجد أسئلة مطابقة لهذا التصنيف")
                } else {
                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(displayedQuestions, key = { it.id }) { q ->
                            val isSelected = state.selectedQuestion?.id == q.id
                            Card(
                                onClick = { onPickQuestion(q) },
                                colors = CardDefaults.cardColors(
                                    containerColor = if (isSelected) {
                                        MaterialTheme.colorScheme.primaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.surface
                                    }
                                ),
                                border = BorderStroke(
                                    width = if (isSelected) 2.dp else 1.dp,
                                    color = if (isSelected) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.outlineVariant
                                    }
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("s2_pick_question_${q.id}")
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    if (q.questionType == QuestionType.QURAN) {
                                        Surface(
                                            shape = MaterialTheme.shapes.small,
                                            color = MaterialTheme.colorScheme.secondaryContainer,
                                            modifier = Modifier.padding(bottom = 6.dp)
                                        ) {
                                            val label = buildString {
                                                append("قرآني")
                                                if (!q.surahName.isNullOrBlank()) append(" • سورة ${q.surahName}")
                                                if (!q.ayahNumber.isNullOrBlank()) append(" (${q.ayahNumber})")
                                            }
                                            Text(
                                                text = label,
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                            )
                                        }
                                    }
                                    Text(
                                        text = q.text,
                                        style = MaterialTheme.typography.bodyLarge
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = "الإجابة: ${q.answer}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    if (isSelected) {
                                        QuestionExtrasBanner(
                                            question = q,
                                            modifier = Modifier.padding(top = 6.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = onCancel,
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                            .testTag("s2_cancel_button")
                    ) {
                        Text("رجوع")
                    }
                    if (state.selectedQuestion != null) {
                        Button(
                            onClick = { onSubmitAnswer(true) },
                            enabled = !isBusy,
                            colors = ButtonDefaults.buttonColors(containerColor = SuccessGreen),
                            modifier = Modifier
                                .weight(1f)
                                .height(50.dp)
                                .testTag("s2_correct_button")
                        ) {
                            Text("✓ صحيح")
                        }
                        Button(
                            onClick = { onSubmitAnswer(false) },
                            enabled = !isBusy,
                            colors = ButtonDefaults.buttonColors(containerColor = ErrorCrimson),
                            modifier = Modifier
                                .weight(1f)
                                .height(50.dp)
                                .testTag("s2_wrong_button")
                        ) {
                            Text("✗ خطأ")
                        }
                    }
                }
            }

            S2Step.DONE -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.CheckCircle,
                        contentDescription = null,
                        tint = SuccessGreen,
                        modifier = Modifier.size(64.dp)
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    Text("اكتملت الفقرة 2 لجميع المتسابقين", style = MaterialTheme.typography.titleLarge)
                    Spacer(modifier = Modifier.height(24.dp))
                    Button(
                        onClick = onFinish,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("s2_done_next_button")
                    ) {
                        Text("الفقرات التالية ←")
                    }
                }
            }
        }
    }
}

@Composable
private fun BoxMessage(text: String) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Text(
            text = text,
            modifier = Modifier.padding(16.dp),
            style = MaterialTheme.typography.bodyMedium
        )
    }
}
