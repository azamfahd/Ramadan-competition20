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
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.domain.model.Question
import com.example.domain.model.Team
import com.example.domain.scoring.ScoringRules
import com.example.presentation.screens.session.Section4State
import com.example.presentation.theme.ErrorCrimson
import com.example.presentation.theme.SuccessGreen

@Composable
fun Section4View(
    state: Section4State,
    isBusy: Boolean,
    onSelectQuestion: (Question) -> Unit,
    onSelectTeam: (Team) -> Unit,
    onSubmit: (Boolean) -> Unit,
    onNext: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .widthIn(max = 720.dp)
            .padding(16.dp)
    ) {
        Text(
            text = "الفقرة 4 — حرة/جماعية إضافية",
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.primary
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = "الإجابة الصحيحة تمنح نقاط السؤال نفسه، والخطأ ${ScoringRules.S4_DEFAULT_WRONG_PENALTY}",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(14.dp))

        if (state.isSubmitted) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(
                    imageVector = Icons.Filled.CheckCircle,
                    contentDescription = null,
                    tint = SuccessGreen,
                    modifier = Modifier.size(56.dp)
                )
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = "✓ انتهت الفقرة 4",
                    style = MaterialTheme.typography.titleLarge
                )
                Spacer(modifier = Modifier.height(20.dp))
                Button(
                    onClick = onNext,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("s4_next_button")
                ) {
                    Text("الفقرة 5 ←")
                }
            }
        } else {
            Text("1. اختر فريقاً:", style = MaterialTheme.typography.titleMedium)
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                state.teams.forEach { team ->
                    FilterChip(
                        selected = state.selectedTeam?.id == team.id,
                        onClick = { onSelectTeam(team) },
                        enabled = !isBusy,
                        label = { Text(team.name) },
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("s4_team_chip_${team.id}")
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))
            Text("2. اختر سؤالاً:", style = MaterialTheme.typography.titleMedium)
            Spacer(modifier = Modifier.height(8.dp))

            if (state.questions.isEmpty()) {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    Text(
                        text = "لا توجد أسئلة متاحة في بنك الأسئلة.",
                        modifier = Modifier.padding(16.dp),
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(state.questions, key = { it.id }) { q ->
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
                                Text(q.text, style = MaterialTheme.typography.bodyLarge)
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "الإجابة: ${q.answer} • ${q.points.coerceAtLeast(1)} نقطة",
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

            Spacer(modifier = Modifier.height(12.dp))
            val canSubmit = !isBusy && state.selectedTeam != null && state.selectedQuestion != null
            val pts = state.selectedQuestion?.points?.coerceAtLeast(1) ?: 0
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
                    Text("✓ صحيح (+$pts)")
                }
                Button(
                    onClick = { onSubmit(false) },
                    enabled = canSubmit,
                    colors = ButtonDefaults.buttonColors(containerColor = ErrorCrimson),
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                        .testTag("s4_wrong_button")
                ) {
                    Text("✗ خطأ (${ScoringRules.S4_DEFAULT_WRONG_PENALTY})")
                }
            }
        }
    }
}
