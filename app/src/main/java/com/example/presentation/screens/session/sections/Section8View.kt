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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.SwapHoriz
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.domain.model.Question
import com.example.domain.model.Team
import com.example.presentation.common.components.parseHexColor
import com.example.presentation.screens.session.Section8State
import com.example.presentation.theme.ErrorCrimson
import com.example.presentation.theme.SuccessGreen

@Composable
fun Section8View(
    state: Section8State,
    isBusy: Boolean,
    nextSectionLabel: String = "التالية",
    onSelectQuestion: (Question) -> Unit,
    onSubmitTeam: (teamId: Int, isCorrect: Boolean, pointsAwarded: Int) -> Unit,
    onTransferPoints: (fromTeamId: Int, toTeamId: Int, points: Int, reason: String) -> Unit,
    onNext: () -> Unit
) {
    var showAyahAnswer by remember { mutableStateOf(false) }
    var showTransferPanel by remember { mutableStateOf(false) }
    var transferFromId by remember(state.teamA?.id) { mutableStateOf(state.teamA?.id) }
    var transferPointsText by remember { mutableStateOf("2") }
    var transferReason by remember { mutableStateOf("تحويل تحدي الفقرة القرآنية") }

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
                imageVector = Icons.Filled.MenuBook,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
            Text(
                text = state.sectionConfig?.name ?: "الفقرة 8 — السؤال الجماعي القرآني",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.primary
            )
        }
        Text(
            text = "يُطرح موضوع أو كلمات مفتاحية على الفريقين لتحديد الآية القرآنية الدالة عليها ومراجعة صحة الاستدلال.",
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
                        label = { Text(q.surahName?.takeIf { it.isNotBlank() } ?: "موضوع ${idx + 1}") },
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
                    text = "لا توجد أسئلة قرآنية مضافة للفقرة 8 بعد. أضف سؤالاً قرآنياً من بنك الأسئلة أو استخدم أداة التحويل أدناه.",
                    modifier = Modifier.padding(16.dp)
                )
            }
        } else {
            val basePoints = currentQuestion.points.coerceAtLeast(3)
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
                                text = "الفقرة القرآنية • $basePoints نقاط",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                        IconButton(onClick = { showAyahAnswer = !showAyahAnswer }) {
                            Icon(
                                imageVector = if (showAyahAnswer) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                contentDescription = if (showAyahAnswer) "إخفاء الآية" else "إظهار الآية المرجعية"
                            )
                        }
                    }

                    Text(
                        text = currentQuestion.text,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )

                    if (showAyahAnswer) {
                        Surface(
                            shape = MaterialTheme.shapes.small,
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                val surahRef = buildString {
                                    if (!currentQuestion.surahName.isNullOrBlank()) {
                                        append("سورة ${currentQuestion.surahName}")
                                        if (!currentQuestion.ayahNumber.isNullOrBlank()) {
                                            append(" • آية ${currentQuestion.ayahNumber}")
                                        }
                                    }
                                }
                                if (surahRef.isNotBlank()) {
                                    Text(
                                        text = surahRef,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                                Text(
                                    text = currentQuestion.answer,
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontWeight = FontWeight.Medium
                                )
                                currentQuestion.explanation?.takeIf { it.isNotBlank() }?.let { exp ->
                                    Text(
                                        text = "وجه الاستدلال: $exp",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }

            state.teamA?.let { teamA ->
                QuranTeamEvaluationCard(
                    team = teamA,
                    points = basePoints,
                    evaluated = state.teamAEvaluated,
                    isBusy = isBusy,
                    tagPrefix = "s8_team_a",
                    onSubmit = { ok, pts -> onSubmitTeam(teamA.id, ok, pts) }
                )
            }
            state.teamB?.let { teamB ->
                QuranTeamEvaluationCard(
                    team = teamB,
                    points = basePoints,
                    evaluated = state.teamBEvaluated,
                    isBusy = isBusy,
                    tagPrefix = "s8_team_b",
                    onSubmit = { ok, pts -> onSubmitTeam(teamB.id, ok, pts) }
                )
            }
        }

        // Optional Transfer Points sub-panel
        OutlinedButton(
            onClick = { showTransferPanel = !showTransferPanel },
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("s8_toggle_transfer_button")
        ) {
            Icon(Icons.Filled.SwapHoriz, contentDescription = null)
            Spacer(modifier = Modifier.size(8.dp))
            Text(if (showTransferPanel) "إخفاء تحويل النقاط" else "تحويل نقاط بين الفريقين (اختياري)")
        }

        if (showTransferPanel && state.teamA != null && state.teamB != null) {
            Card(
                shape = MaterialTheme.shapes.medium,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("تحويل نقاط مباشر", style = MaterialTheme.typography.titleMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(state.teamA, state.teamB).forEach { t ->
                            FilterChip(
                                selected = transferFromId == t.id,
                                onClick = { transferFromId = t.id },
                                label = { Text("من: ${t.name}") }
                            )
                        }
                    }
                    OutlinedTextField(
                        value = transferPointsText,
                        onValueChange = { transferPointsText = it.filter { ch -> ch.isDigit() } },
                        label = { Text("عدد النقاط المحولة") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = transferReason,
                        onValueChange = { transferReason = it },
                        label = { Text("سبب التحويل") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    val fromTeam = if (transferFromId == state.teamB.id) state.teamB else state.teamA
                    val toTeam = if (fromTeam.id == state.teamA.id) state.teamB else state.teamA
                    val pts = transferPointsText.toIntOrNull() ?: 0
                    Button(
                        onClick = {
                            if (pts > 0) {
                                onTransferPoints(fromTeam.id, toTeam.id, pts, transferReason)
                                showTransferPanel = false
                            }
                        },
                        enabled = !isBusy && pts > 0,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("s8_confirm_transfer_button")
                    ) {
                        Text("تحويل $pts نقطة من ${fromTeam.name} إلى ${toTeam.name}")
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))
        val done = state.teamAEvaluated && state.teamBEvaluated
        if (done) {
            Button(
                onClick = onNext,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("s8_next_button")
            ) {
                Text("التالي ← $nextSectionLabel")
            }
        } else {
            OutlinedButton(
                onClick = onNext,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("s8_skip_button")
            ) {
                Text("تخطي / متابعة ← $nextSectionLabel")
            }
        }
    }
}

@Composable
private fun QuranTeamEvaluationCard(
    team: Team,
    points: Int,
    evaluated: Boolean,
    isBusy: Boolean,
    tagPrefix: String,
    onSubmit: (Boolean, Int) -> Unit
) {
    val accent = parseHexColor(team.color, MaterialTheme.colorScheme.primary)
    var recitationOk by remember(team.id) { mutableStateOf(true) }
    var meaningMatches by remember(team.id) { mutableStateOf(true) }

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
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = recitationOk, onCheckedChange = { recitationOk = it })
                    Text("صحة نص الآية والمرجع", style = MaterialTheme.typography.bodySmall)
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = meaningMatches, onCheckedChange = { meaningMatches = it })
                    Text("صحة الاستدلال وارتباطه بالموضوع", style = MaterialTheme.typography.bodySmall)
                }

                val approved = recitationOk && meaningMatches
                val partialPts = (points / 2).coerceAtLeast(1)
                val awardedPts = if (approved) points else if (recitationOk || meaningMatches) partialPts else 0

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = { onSubmit(true, awardedPts) },
                        enabled = !isBusy && awardedPts > 0,
                        colors = ButtonDefaults.buttonColors(containerColor = SuccessGreen),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("${tagPrefix}_approve")
                    ) {
                        Text(if (approved) "✓ استدلال صحيح (+$points)" else "✓ قبول جزئي (+$awardedPts)")
                    }
                    Button(
                        onClick = { onSubmit(false, -1) },
                        enabled = !isBusy,
                        colors = ButtonDefaults.buttonColors(containerColor = ErrorCrimson),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("${tagPrefix}_reject")
                    ) {
                        Text("✗ غير مطابق (-1)")
                    }
                }
            }
        }
    }
}
