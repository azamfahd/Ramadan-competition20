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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.domain.model.Question
import com.example.domain.model.Team
import com.example.domain.scoring.ScoringRules
import com.example.presentation.common.components.parseHexColor
import com.example.presentation.screens.session.Section7State
import com.example.presentation.theme.ErrorCrimson
import com.example.presentation.theme.SuccessGreen
import kotlin.math.roundToInt

@Composable
fun Section7View(
    state: Section7State,
    isBusy: Boolean,
    nextSectionLabel: String = "التالية",
    onSelectQuestion: (Question) -> Unit,
    onSelectSpeedWinner: (Int?) -> Unit,
    onSubmitTeam: (teamId: Int, isCorrect: Boolean, pointsAwarded: Int) -> Unit,
    onNext: () -> Unit
) {
    var showAnswer by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .widthIn(max = 720.dp)
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = state.sectionConfig?.name ?: "الفقرة 7 — السؤال المشترك",
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.primary
        )
        Text(
            text = "سؤال مشترك على الورقة يُقيّم فيه كل فريق حسب الصعوبة وإجابة الورقة مع خيار أفضلية السرعة (+1).",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        val currentQuestion = state.selectedQuestion ?: state.questions.firstOrNull()
        if (state.questions.size > 1) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                state.questions.take(4).forEachIndexed { index, q ->
                    FilterChip(
                        selected = currentQuestion?.id == q.id,
                        onClick = { onSelectQuestion(q) },
                        label = { Text("سؤال ${index + 1}") },
                        modifier = Modifier.height(44.dp)
                    )
                }
            }
        }

        if (currentQuestion == null) {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "لا توجد أسئلة متاحة حالياً. يمكنك إضافة أسئلة للفقرة 7 من بنك الأسئلة أو التخطي للفقرة التالية.",
                    modifier = Modifier.padding(16.dp),
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        } else {
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
                ),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.3f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = MaterialTheme.shapes.small,
                            color = MaterialTheme.colorScheme.primary
                        ) {
                            Text(
                                text = "${currentQuestion.questionType.labelAr} • حتى ${currentQuestion.points.coerceAtLeast(ScoringRules.S7_CORRECT)} نقاط",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                        IconButton(onClick = { showAnswer = !showAnswer }) {
                            Icon(
                                imageVector = if (showAnswer) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                contentDescription = if (showAnswer) "إخفاء الإجابة" else "إظهار الإجابة"
                            )
                        }
                    }

                    Text(
                        text = currentQuestion.text,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )

                    if (currentQuestion.options.isNotEmpty()) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            currentQuestion.options.forEachIndexed { idx, opt ->
                                val isCorrectOpt = currentQuestion.correctOptionIndex == idx && showAnswer
                                Surface(
                                    shape = MaterialTheme.shapes.small,
                                    color = if (isCorrectOpt) SuccessGreen.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surface,
                                    border = BorderStroke(
                                        1.dp,
                                        if (isCorrectOpt) SuccessGreen else MaterialTheme.colorScheme.outlineVariant
                                    ),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = "${idx + 1}. $opt",
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                }
                            }
                        }
                    }

                    if (showAnswer) {
                        Surface(
                            shape = MaterialTheme.shapes.small,
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Text(
                                    text = "الإجابة النموذجية: ${currentQuestion.answer}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                currentQuestion.explanation?.takeIf { it.isNotBlank() }?.let { exp ->
                                    Text(
                                        text = "معيار التصحيح: $exp",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Speed bonus selector
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Filled.Bolt, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                Text("أسرع فريق (+1):", style = MaterialTheme.typography.labelLarge)
                listOfNotNull(state.teamA, state.teamB).forEach { team ->
                    FilterChip(
                        selected = state.speedWinnerTeamId == team.id,
                        onClick = {
                            onSelectSpeedWinner(if (state.speedWinnerTeamId == team.id) null else team.id)
                        },
                        label = { Text(team.name) }
                    )
                }
            }

            val maxPts = currentQuestion.points.coerceAtLeast(ScoringRules.S7_CORRECT)
            state.teamA?.let { teamA ->
                SharedTeamEvaluationCard(
                    team = teamA,
                    maxPoints = maxPts,
                    speedBonus = if (state.speedWinnerTeamId == teamA.id) 1 else 0,
                    evaluated = state.teamAEvaluated,
                    isBusy = isBusy,
                    tagPrefix = "s7_team_a",
                    onSubmit = { ok, pts -> onSubmitTeam(teamA.id, ok, pts) }
                )
            }
            state.teamB?.let { teamB ->
                SharedTeamEvaluationCard(
                    team = teamB,
                    maxPoints = maxPts,
                    speedBonus = if (state.speedWinnerTeamId == teamB.id) 1 else 0,
                    evaluated = state.teamBEvaluated,
                    isBusy = isBusy,
                    tagPrefix = "s7_team_b",
                    onSubmit = { ok, pts -> onSubmitTeam(teamB.id, ok, pts) }
                )
            }
        }

        Spacer(modifier = Modifier.height(6.dp))
        val bothDone = state.teamAEvaluated && state.teamBEvaluated
        if (bothDone) {
            Button(
                onClick = onNext,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("s7_next_button")
            ) {
                Text("التالي ← $nextSectionLabel")
            }
        } else {
            OutlinedButton(
                onClick = onNext,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("s7_skip_button")
            ) {
                Text("تخطي / متابعة ← $nextSectionLabel")
            }
        }
    }
}

@Composable
private fun SharedTeamEvaluationCard(
    team: Team,
    maxPoints: Int,
    speedBonus: Int,
    evaluated: Boolean,
    isBusy: Boolean,
    tagPrefix: String,
    onSubmit: (Boolean, Int) -> Unit
) {
    val accent = parseHexColor(team.color, MaterialTheme.colorScheme.primary)
    var selectedPoints by remember(team.id, maxPoints) { mutableIntStateOf(maxPoints) }

    Card(
        shape = MaterialTheme.shapes.medium,
        border = BorderStroke(1.dp, accent.copy(alpha = 0.4f)),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(team.name, style = MaterialTheme.typography.titleMedium, color = accent)
                if (evaluated) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            Icons.Filled.CheckCircle,
                            contentDescription = "تم التقييم",
                            tint = SuccessGreen,
                            modifier = Modifier.size(18.dp)
                        )
                        Text("تم التقييم", style = MaterialTheme.typography.labelMedium, color = SuccessGreen)
                    }
                } else if (speedBonus > 0) {
                    Text(
                        text = "+$speedBonus سرعة",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
            }

            if (!evaluated) {
                if (maxPoints > 1) {
                    Column {
                        Text(
                            text = "نقاط الإجابة: $selectedPoints من $maxPoints" +
                                if (speedBonus > 0) " (+$speedBonus سرعة)" else "",
                            style = MaterialTheme.typography.bodySmall
                        )
                        Slider(
                            value = selectedPoints.toFloat(),
                            onValueChange = { selectedPoints = it.roundToInt().coerceIn(1, maxPoints) },
                            valueRange = 1f..maxPoints.toFloat(),
                            steps = (maxPoints - 2).coerceAtLeast(0)
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = { onSubmit(true, selectedPoints + speedBonus) },
                        enabled = !isBusy,
                        colors = ButtonDefaults.buttonColors(containerColor = SuccessGreen),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("${tagPrefix}_correct")
                    ) {
                        Text("✓ صحيح (+${selectedPoints + speedBonus})")
                    }
                    OutlinedButton(
                        onClick = { onSubmit(false, 0) },
                        enabled = !isBusy,
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("${tagPrefix}_skip")
                    ) {
                        Text("لم يجب (0)")
                    }
                    Button(
                        onClick = { onSubmit(false, ScoringRules.S7_WRONG) },
                        enabled = !isBusy,
                        colors = ButtonDefaults.buttonColors(containerColor = ErrorCrimson),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("${tagPrefix}_wrong")
                    ) {
                        Text("✗ خطأ (${ScoringRules.S7_WRONG})")
                    }
                }
            }
        }
    }
}
