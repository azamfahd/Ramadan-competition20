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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.domain.model.Contestant
import com.example.domain.model.Question
import com.example.presentation.common.components.ScoreBadge
import com.example.presentation.common.components.parseHexColor
import com.example.presentation.screens.session.S1Step
import com.example.presentation.screens.session.Section1State
import com.example.presentation.theme.ErrorCrimson
import com.example.presentation.theme.SuccessGreen

@Composable
fun Section1View(
    state: Section1State,
    isBusy: Boolean,
    onSelectAxis: (Int) -> Unit,
    onResetAxis: () -> Unit,
    onSubmitAnswer: (Contestant, Int, Int, Boolean) -> Unit,
    onNextAfterTeamA: () -> Unit,
    onBackToTeamA: () -> Unit,
    onNextAfterTeamB: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .widthIn(max = 720.dp)
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
    ) {
        Text(
            text = "الفقرة 1 — جماعية",
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.primary
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = "سؤال جماعي لكل فريق (+2 للصح، -1 للخطأ لكل متسابق)",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(16.dp))

        when (state.step) {
            S1Step.PICK_AXIS -> {
                Text("اختر المحور:", style = MaterialTheme.typography.titleMedium)
                Spacer(modifier = Modifier.height(10.dp))
                if (state.axes.isEmpty()) {
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "لا توجد محاور بعد. أضف سؤالين على الأقل في الفقرة 1 مع محور من بنك الأسئلة.",
                            modifier = Modifier.padding(16.dp),
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                } else {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        state.axes.forEach { ax ->
                            val qCount = state.axisQuestionCounts[ax.id] ?: 0
                            ElevatedButton(
                                onClick = { onSelectAxis(ax.id) },
                                enabled = !isBusy,
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("s1_axis_button_${ax.id}")
                            ) {
                                Text("${ax.name} ($qCount)")
                            }
                        }
                    }
                }
                if (state.error != null) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = state.error,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }

            S1Step.ANSWER_TEAM_A -> {
                val team = state.teamA ?: return@Column
                val question = state.teamAQuestion ?: return@Column

                if (state.answeredContestantIds.isEmpty()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        TextButton(onClick = onResetAxis) {
                            Icon(
                                imageVector = Icons.Filled.Refresh,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("تغيير المحور")
                        }
                    }
                }

                TeamAnswerPanel(
                    teamName = team.name,
                    teamColorHex = team.color,
                    teamPoints = team.totalPoints,
                    question = question,
                    contestants = state.teamAContestants,
                    answeredIds = state.answeredContestantIds,
                    isBusy = isBusy,
                    onMark = { contestant, isCorrect ->
                        onSubmitAnswer(contestant, team.id, question.id, isCorrect)
                    }
                )
                Spacer(modifier = Modifier.height(16.dp))
                val allAnswered = state.teamAContestants.isNotEmpty() &&
                    state.teamAContestants.all { it.id in state.answeredContestantIds }
                Button(
                    onClick = onNextAfterTeamA,
                    enabled = allAnswered && !isBusy,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("s1_next_team_b_button")
                ) {
                    Text("التالي ← الفريق الثاني")
                }
            }

            S1Step.ANSWER_TEAM_B -> {
                val team = state.teamB ?: return@Column
                val question = state.teamBQuestion ?: return@Column

                TeamAnswerPanel(
                    teamName = team.name,
                    teamColorHex = team.color,
                    teamPoints = team.totalPoints,
                    question = question,
                    contestants = state.teamBContestants,
                    answeredIds = state.answeredContestantIds,
                    isBusy = isBusy,
                    onMark = { contestant, isCorrect ->
                        onSubmitAnswer(contestant, team.id, question.id, isCorrect)
                    }
                )
                Spacer(modifier = Modifier.height(16.dp))
                val allAnswered = state.teamBContestants.isNotEmpty() &&
                    state.teamBContestants.all { it.id in state.answeredContestantIds }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onBackToTeamA,
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                    ) {
                        Text("الفريق الأول")
                    }
                    Button(
                        onClick = onNextAfterTeamB,
                        enabled = allAnswered && !isBusy,
                        modifier = Modifier
                            .weight(2f)
                            .height(50.dp)
                            .testTag("s1_finish_button")
                    ) {
                        Text("إنهاء الفقرة ← التالية")
                    }
                }
            }

            S1Step.DONE -> {
                Text("تم إكمال الفقرة 1", style = MaterialTheme.typography.titleLarge)
            }
        }
    }
}

@Composable
private fun TeamAnswerPanel(
    teamName: String,
    teamColorHex: String,
    teamPoints: Int,
    question: Question,
    contestants: List<Contestant>,
    answeredIds: Set<Int>,
    isBusy: Boolean,
    onMark: (Contestant, Boolean) -> Unit
) {
    val accent = parseHexColor(teamColorHex, MaterialTheme.colorScheme.primary)
    Card(
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.6f)
        ),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.35f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "الفريق: $teamName",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                ScoreBadge(points = teamPoints, accentColor = accent)
            }
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = "السؤال: ${question.text}",
                style = MaterialTheme.typography.bodyLarge
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "الإجابة الصحيحة: ${question.answer}",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.primary
            )
            QuestionExtrasBanner(
                question = question,
                modifier = Modifier.padding(top = 8.dp)
            )
        }
    }

    Spacer(modifier = Modifier.height(12.dp))

    if (contestants.isEmpty()) {
        Text(
            text = "لا يوجد متسابقون مسجلون لهذا الفريق",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.error
        )
    } else {
        contestants.forEach { contestant ->
            val answered = contestant.id in answeredIds
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp)
                    .testTag("s1_contestant_card_${contestant.id}"),
                colors = CardDefaults.cardColors(
                    containerColor = if (answered) {
                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.3f)
                    } else {
                        MaterialTheme.colorScheme.surface
                    }
                ),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "${contestant.displayNumber}. ${contestant.name}",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = "${contestant.totalPoints} نقطة",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    if (answered) {
                        Surface(
                            shape = MaterialTheme.shapes.small,
                            color = SuccessGreen.copy(alpha = 0.14f)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Check,
                                    contentDescription = "تم التسجيل",
                                    tint = SuccessGreen,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "تم",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = SuccessGreen
                                )
                            }
                        }
                    } else {
                        IconButton(
                            onClick = { onMark(contestant, true) },
                            enabled = !isBusy,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("s1_correct_button_${contestant.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Check,
                                contentDescription = "إجابة صحيحة",
                                tint = SuccessGreen
                            )
                        }
                        IconButton(
                            onClick = { onMark(contestant, false) },
                            enabled = !isBusy,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("s1_wrong_button_${contestant.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = "إجابة خاطئة",
                                tint = ErrorCrimson
                            )
                        }
                    }
                }
            }
        }
    }
}
