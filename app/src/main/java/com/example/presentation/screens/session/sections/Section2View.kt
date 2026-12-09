package com.example.presentation.screens.session.sections

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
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
import androidx.compose.runtime.mutableStateOf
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
import com.example.domain.model.SectionDefaults
import com.example.presentation.screens.session.S2Step
import com.example.presentation.screens.session.Section2State
import com.example.presentation.theme.ErrorCrimson
import com.example.presentation.theme.SuccessGreen

@Composable
fun Section2View(
    state: Section2State,
    isBusy: Boolean,
    nextSectionLabel: String = "التالية",
    onPickContestant: (Contestant) -> Unit,
    onSelectSlot: (Int) -> Unit,
    onPickQuestion: (Question) -> Unit,
    onSubmitAnswer: (isCorrect: Boolean, oralFallback: Boolean) -> Unit,
    onCancel: () -> Unit,
    onFinish: () -> Unit
) {
    val cfg = state.sectionConfig ?: SectionDefaults.byId(2)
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
                text = cfg.name,
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.primary
            )
            Surface(
                shape = MaterialTheme.shapes.small,
                color = MaterialTheme.colorScheme.secondaryContainer
            ) {
                Text(
                    text = "مكتمل: ${state.completedContestantIds.size} / ${state.allContestants.size}",
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = "لكل متسابق 4 أسئلة (حرف بدون خصم، 3 اختيارات، أمثال، قرآن) • الكامل +4 / -3",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(10.dp))

        when (state.step) {
            S2Step.PICK_CONTESTANT -> {
                Text("اختر رقم/اسم المتسابق:", style = MaterialTheme.typography.titleMedium)
                Spacer(modifier = Modifier.height(8.dp))
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(state.allContestants, key = { it.id }) { c ->
                        val slotsDone = state.slotAnswersByContestant[c.id].orEmpty()
                        val isAllDone = slotsDone.size >= 4
                        Card(
                            onClick = { onPickContestant(c) },
                            shape = MaterialTheme.shapes.medium,
                            colors = CardDefaults.cardColors(
                                containerColor = if (isAllDone) {
                                    SuccessGreen.copy(alpha = 0.08f)
                                } else {
                                    MaterialTheme.colorScheme.surface
                                }
                            ),
                            border = BorderStroke(
                                1.dp,
                                if (isAllDone) SuccessGreen.copy(alpha = 0.5f)
                                else MaterialTheme.colorScheme.outlineVariant
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("s2_pick_contestant_${c.id}")
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "${c.displayNumber}. ${c.name}",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = "${slotsDone.size}/4 أسئلة • ${c.totalPoints} ن",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (isAllDone) SuccessGreen else MaterialTheme.colorScheme.primary
                                    )
                                }
                                Spacer(modifier = Modifier.height(6.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    SectionDefaults.section2Slots.forEach { slot ->
                                        val res = slotsDone[slot.slotIndex]
                                        val bgColor = when (res) {
                                            true -> SuccessGreen.copy(alpha = 0.16f)
                                            false -> ErrorCrimson.copy(alpha = 0.14f)
                                            null -> MaterialTheme.colorScheme.surfaceVariant
                                        }
                                        val txtColor = when (res) {
                                            true -> SuccessGreen
                                            false -> ErrorCrimson
                                            null -> MaterialTheme.colorScheme.onSurfaceVariant
                                        }
                                        Surface(
                                            shape = MaterialTheme.shapes.small,
                                            color = bgColor
                                        ) {
                                            val mark = when (res) {
                                                true -> "✓ "
                                                false -> "✗ "
                                                null -> ""
                                            }
                                            Text(
                                                text = "$mark${slot.shortTitleAr}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = txtColor,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                if (state.remaining.isEmpty()) {
                    Button(
                        onClick = onFinish,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("s2_finish_button")
                    ) {
                        Text("إنهاء الفقرة ← $nextSectionLabel")
                    }
                } else {
                    OutlinedButton(
                        onClick = onFinish,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("s2_finish_button")
                    ) {
                        Text("إنهاء الفقرة ← $nextSectionLabel")
                    }
                }
            }

            S2Step.PICK_QUESTION -> {
                val contestant = state.currentContestant ?: return@Column
                val contestantSlots = state.slotAnswersByContestant[contestant.id].orEmpty()
                val activeSlot = state.activeSlotIndex.coerceIn(0, 3)
                val slotSpec = SectionDefaults.section2Slots[activeSlot]
                var showAllPool by remember(activeSlot) { mutableStateOf(false) }

                val slotQuestions = state.availableQuestions.filter { q ->
                    when (activeSlot) {
                        0 -> q.questionType == QuestionType.LETTER || q.category.contains("حرف")
                        1 -> q.questionType == QuestionType.MCQ || q.category.contains("اختيار")
                        2 -> q.category.contains("مثل") || q.category.contains("أمثال")
                        3 -> q.questionType == QuestionType.QURAN || q.category.contains("قرآن")
                        else -> true
                    }
                }
                val displayedQuestions = if (showAllPool || slotQuestions.isEmpty()) {
                    state.availableQuestions
                } else {
                    slotQuestions
                }

                Text(
                    text = "المتسابق: ${contestant.displayNumber}. ${contestant.name} (${contestantSlots.size}/4)",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(6.dp))

                // 4 Sequential Slot Tabs
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    SectionDefaults.section2Slots.forEach { slot ->
                        val slotAnswered = slot.slotIndex in contestantSlots
                        FilterChip(
                            selected = activeSlot == slot.slotIndex,
                            onClick = { onSelectSlot(slot.slotIndex) },
                            label = {
                                val prefix = if (slotAnswered) "✓ " else ""
                                Text("$prefix${slot.titleAr}")
                            },
                            modifier = Modifier.testTag("s2_slot_tab_${slot.slotIndex}")
                        )
                    }
                }

                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.6f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 6.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = slotSpec.ruleSummary,
                            style = MaterialTheme.typography.labelMedium,
                            modifier = Modifier.weight(1f)
                        )
                        FilterChip(
                            selected = showAllPool,
                            onClick = { showAllPool = !showAllPool },
                            label = { Text(if (showAllPool) "أسئلة النمط" else "كل الأسئلة") }
                        )
                    }
                }

                if (displayedQuestions.isEmpty()) {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                    ) {
                        Text(
                            text = "لا توجد أسئلة مضافة في بنك الأسئلة لهذا النمط حالياً. يمكنك تسجيل الإجابة شفهياً بالأزرار أدناه.",
                            modifier = Modifier.padding(16.dp),
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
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
                                    Text(text = q.text, style = MaterialTheme.typography.bodyLarge)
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
                val isSlotAlreadyAnswered = activeSlot in contestantSlots
                val wrongLabel = if (activeSlot == 0) "✗ خطأ (0)" else "✗ خطأ (${cfg.wrongPenalty})"
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = onCancel,
                        modifier = Modifier
                            .weight(0.8f)
                            .height(50.dp)
                            .testTag("s2_cancel_button")
                    ) {
                        Text("رجوع")
                    }
                    val oralFallback = state.selectedQuestion == null
                    Button(
                        onClick = { onSubmitAnswer(true, oralFallback) },
                        enabled = !isBusy && !isSlotAlreadyAnswered,
                        colors = ButtonDefaults.buttonColors(containerColor = SuccessGreen),
                        modifier = Modifier
                            .weight(1.1f)
                            .height(50.dp)
                            .testTag("s2_correct_button")
                    ) {
                        Text("✓ صحيح (+${cfg.correctPoints})")
                    }
                    Button(
                        onClick = { onSubmitAnswer(false, oralFallback) },
                        enabled = !isBusy && !isSlotAlreadyAnswered,
                        colors = ButtonDefaults.buttonColors(containerColor = ErrorCrimson),
                        modifier = Modifier
                            .weight(1.1f)
                            .height(50.dp)
                            .testTag("s2_wrong_button")
                    ) {
                        Text(wrongLabel)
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
                    Text("اكتملت الفقرة الفردية لجميع المتسابقين", style = MaterialTheme.typography.titleLarge)
                    Spacer(modifier = Modifier.height(24.dp))
                    Button(
                        onClick = onFinish,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("s2_done_next_button")
                    ) {
                        Text("التالي ← $nextSectionLabel")
                    }
                }
            }
        }
    }
}
