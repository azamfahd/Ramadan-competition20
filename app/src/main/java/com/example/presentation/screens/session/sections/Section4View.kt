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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.domain.model.Question
import com.example.domain.model.SectionDefaults
import com.example.domain.model.Team
import com.example.presentation.common.components.parseHexColor
import com.example.presentation.screens.session.Section4State
import com.example.presentation.theme.ErrorCrimson
import com.example.presentation.theme.SuccessGreen

@Composable
fun Section4View(
    state: Section4State,
    isBusy: Boolean,
    nextSectionLabel: String = "التالية",
    onSelectTopic: (String) -> Unit,
    onSelectQuestion: (Question) -> Unit,
    onSelectTeam: (Team) -> Unit,
    onSubmit: (Boolean) -> Unit,
    onNext: () -> Unit
) {
    val cfg = state.sectionConfig ?: SectionDefaults.byId(4)
    val correctPts = cfg.correctPoints.coerceAtLeast(1)
    val wrongPen = cfg.wrongPenalty
    val topics = listOf("الكل", "إسلاميات", "تاريخ", "منوعات")
    val filteredQuestions = if (state.selectedTopic == "الكل") {
        state.questions
    } else {
        state.questions.filter { it.category.contains(state.selectedTopic) }
            .ifEmpty { state.questions }
    }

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
                    text = "جولات: ${state.roundsCount}",
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = "إسلاميات، تاريخ، منوعات • +$correctPts للصحيح • $wrongPen للخطأ ويتحول الدور تلقائياً للفريق الآخر",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(10.dp))

        // Topic Filter Chips
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            topics.forEach { topic ->
                FilterChip(
                    selected = state.selectedTopic == topic,
                    onClick = { onSelectTopic(topic) },
                    label = { Text(topic) },
                    modifier = Modifier.testTag("s4_topic_chip_$topic")
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))
        Text("الدور الحالي:", style = MaterialTheme.typography.titleMedium)
        Spacer(modifier = Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            state.teams.forEach { team ->
                val accent = parseHexColor(team.color, MaterialTheme.colorScheme.primary)
                val selected = state.selectedTeam?.id == team.id
                FilterChip(
                    selected = selected,
                    onClick = { onSelectTeam(team) },
                    enabled = !isBusy,
                    label = {
                        Text(
                            text = if (selected) "الدور: ${team.name}" else team.name,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                            color = if (selected) accent else MaterialTheme.colorScheme.onSurface
                        )
                    },
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("s4_team_chip_${team.id}")
                )
            }
        }

        if (!state.lastTurnMessage.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(8.dp))
            Surface(
                shape = MaterialTheme.shapes.small,
                color = MaterialTheme.colorScheme.secondaryContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = state.lastTurnMessage,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))
        Text("اختر سؤالاً (رقم 1 أو 2):", style = MaterialTheme.typography.titleMedium)
        Spacer(modifier = Modifier.height(6.dp))

        if (filteredQuestions.isEmpty()) {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
            ) {
                Text(
                    text = "لا توجد أسئلة متاحة في بنك الأسئلة لهذه الفقرة.",
                    modifier = Modifier.padding(16.dp),
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                itemsIndexed(filteredQuestions, key = { _, q -> q.id }) { idx, q ->
                    val selected = state.selectedQuestion?.id == q.id
                    Card(
                        onClick = { onSelectQuestion(q) },
                        colors = CardDefaults.cardColors(
                            containerColor = if (selected) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surface
                            }
                        ),
                        border = BorderStroke(
                            width = if (selected) 2.dp else 1.dp,
                            color = if (selected) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.outlineVariant
                            }
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("s4_question_card_${q.id}")
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "سؤال #${idx + 1} • ${q.category}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                if (q.isUsed) {
                                    Text("مُستخدم", style = MaterialTheme.typography.labelSmall)
                                }
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(q.text, style = MaterialTheme.typography.bodyLarge)
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "الإجابة: ${q.answer}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (selected) {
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
        val canSubmit = !isBusy && state.selectedTeam != null && state.selectedQuestion != null
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Button(
                onClick = { onSubmit(true) },
                enabled = canSubmit,
                colors = ButtonDefaults.buttonColors(containerColor = SuccessGreen),
                modifier = Modifier
                    .weight(1f)
                    .height(50.dp)
                    .testTag("s4_correct_button")
            ) {
                Text("✓ صحيح (+$correctPts)")
            }
            Button(
                onClick = { onSubmit(false) },
                enabled = canSubmit,
                colors = ButtonDefaults.buttonColors(containerColor = ErrorCrimson),
                modifier = Modifier
                    .weight(1.2f)
                    .height(50.dp)
                    .testTag("s4_wrong_button")
            ) {
                Text("✗ خطأ ($wrongPen وتبادل الدور)")
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        OutlinedButton(
            onClick = onNext,
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("s4_next_button")
        ) {
            Text("إنهاء الفقرة ← $nextSectionLabel")
        }
    }
}
