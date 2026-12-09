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
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import com.example.presentation.screens.session.Section9State
import com.example.presentation.theme.ErrorCrimson
import com.example.presentation.theme.SuccessGreen
import kotlin.math.roundToInt

@Composable
fun Section9View(
    state: Section9State,
    isBusy: Boolean,
    hasNextSection: Boolean = false,
    nextSectionLabel: String = "التالية",
    onSelectQuestion: (Question) -> Unit,
    onSubmitTeam: (teamId: Int, isCorrect: Boolean, pointsAwarded: Int, notes: String) -> Unit,
    onNext: () -> Unit = {},
    onFinishDay: () -> Unit
) {
    var showReference by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .widthIn(max = 720.dp)
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.EmojiEvents,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.secondary
            )
            Text(
                text = state.sectionConfig?.name ?: "السؤال الختامي المفتوح",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.primary
            )
        }
        Text(
            text = "السؤال الختامي التحليلي: يُقيّم كل فريق وفق معايير الجودة والشمول حتى الحد الأعلى لنقاط الفقرة.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        val currentQuestion = state.selectedQuestion ?: state.questions.firstOrNull()
        if (state.questions.size > 1) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                state.questions.take(4).forEachIndexed { idx, q ->
                    FilterChip(
                        selected = currentQuestion?.id == q.id,
                        onClick = { onSelectQuestion(q) },
                        label = { Text("موضوع ${idx + 1}") },
                        modifier = Modifier.height(44.dp)
                    )
                }
            }
        }

        val maxPoints = (currentQuestion?.points ?: ScoringRules.S9_CORRECT).coerceAtLeast(5)
        if (currentQuestion != null) {
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
                ),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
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
                                text = "الحد الأعلى: $maxPoints نقاط",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                        IconButton(onClick = { showReference = !showReference }) {
                            Icon(
                                imageVector = if (showReference) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                contentDescription = "إظهار المرجع"
                            )
                        }
                    }

                    Text(
                        text = currentQuestion.text,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )

                    if (showReference) {
                        Surface(
                            shape = MaterialTheme.shapes.small,
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    text = "العناصر المرجعية: ${currentQuestion.answer}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                currentQuestion.explanation?.takeIf { it.isNotBlank() }?.let { exp ->
                                    Text(text = exp, style = MaterialTheme.typography.bodySmall)
                                }
                            }
                        }
                    }
                }
            }
        } else {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "لا توجد أسئلة مفتوحة مضافة للفقرة 9. أضف سؤالاً مفتوحاً من بنك الأسئلة أو أنهِ اليوم.",
                    modifier = Modifier.padding(16.dp)
                )
            }
        }

        state.teamA?.let { teamA ->
            FinalRubricCard(
                team = teamA,
                maxPoints = maxPoints,
                evaluated = state.teamAEvaluated,
                isBusy = isBusy,
                tagPrefix = "s9_team_a",
                onSubmit = { ok, pts, notes -> onSubmitTeam(teamA.id, ok, pts, notes) }
            )
        }
        state.teamB?.let { teamB ->
            FinalRubricCard(
                team = teamB,
                maxPoints = maxPoints,
                evaluated = state.teamBEvaluated,
                isBusy = isBusy,
                tagPrefix = "s9_team_b",
                onSubmit = { ok, pts, notes -> onSubmitTeam(teamB.id, ok, pts, notes) }
            )
        }

        Spacer(modifier = Modifier.height(6.dp))
        Button(
            onClick = if (hasNextSection) onNext else onFinishDay,
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp)
                .testTag("s9_finish_day_button")
        ) {
            Text(
                text = when {
                    hasNextSection -> "التالي ← $nextSectionLabel"
                    state.teamAEvaluated && state.teamBEvaluated -> "إنهاء اليوم وعرض الملخص الختامي"
                    else -> "إنهاء اليوم والملخص"
                },
                style = MaterialTheme.typography.labelLarge
            )
        }
    }
}

@Composable
private fun FinalRubricCard(
    team: Team,
    maxPoints: Int,
    evaluated: Boolean,
    isBusy: Boolean,
    tagPrefix: String,
    onSubmit: (Boolean, Int, String) -> Unit
) {
    val accent = parseHexColor(team.color, MaterialTheme.colorScheme.primary)
    val criteriaLabels = listOf(
        "صحة المعلومات",
        "اكتمال الإجابة",
        "الارتباط بالموضوع",
        "دقة التفاصيل",
        "جودة الاستدلال"
    )
    var checkedCriteria by remember(team.id) { mutableStateOf(setOf(0, 1, 2)) }
    var awardedPoints by remember(team.id, maxPoints) {
        mutableIntStateOf(((3f / criteriaLabels.size) * maxPoints).roundToInt().coerceIn(1, maxPoints))
    }
    var notes by remember(team.id) { mutableStateOf("") }

    Card(
        shape = MaterialTheme.shapes.medium,
        border = BorderStroke(1.dp, accent.copy(alpha = 0.4f)),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(team.name, style = MaterialTheme.typography.titleMedium, color = accent)
                if (evaluated) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = SuccessGreen, modifier = Modifier.size(18.dp))
                        Text("تم الاعتماد", style = MaterialTheme.typography.labelMedium, color = SuccessGreen)
                    }
                }
            }

            if (!evaluated) {
                criteriaLabels.forEachIndexed { idx, label ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(
                            checked = idx in checkedCriteria,
                            onCheckedChange = { checked ->
                                val next = if (checked) checkedCriteria + idx else checkedCriteria - idx
                                checkedCriteria = next
                                val ratio = next.size.toFloat() / criteriaLabels.size
                                awardedPoints = (ratio * maxPoints).roundToInt().coerceIn(0, maxPoints)
                            }
                        )
                        Text(label, style = MaterialTheme.typography.bodySmall)
                    }
                }

                Text(
                    text = "الدرجة المقترحة: $awardedPoints من $maxPoints",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary
                )
                Slider(
                    value = awardedPoints.toFloat(),
                    onValueChange = { awardedPoints = it.roundToInt().coerceIn(0, maxPoints) },
                    valueRange = 0f..maxPoints.toFloat(),
                    steps = (maxPoints - 1).coerceAtLeast(0)
                )

                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("ملاحظات المدير (اختياري)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = {
                            onSubmit(true, awardedPoints.coerceAtLeast(1), notes)
                        },
                        enabled = !isBusy && awardedPoints > 0,
                        colors = ButtonDefaults.buttonColors(containerColor = SuccessGreen),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("${tagPrefix}_approve")
                    ) {
                        Text("✓ اعتماد (+${awardedPoints.coerceAtLeast(1)})")
                    }
                    Button(
                        onClick = { onSubmit(false, ScoringRules.S9_WRONG, notes) },
                        enabled = !isBusy,
                        colors = ButtonDefaults.buttonColors(containerColor = ErrorCrimson),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("${tagPrefix}_wrong")
                    ) {
                        Text("✗ غير مستوفية (${ScoringRules.S9_WRONG})")
                    }
                }
            }
        }
    }
}
