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
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedButton
import androidx.compose.material3.FilterChip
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
import com.example.domain.model.SectionDefaults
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
    nextSectionLabel: String = "التالية",
    onSelectAxis: (Int) -> Unit,
    onSelectQuestionChoice: (Int) -> Unit,
    onResetAxis: () -> Unit,
    onSubmitTeamDecision: (teamId: Int, questionId: Int?, isCorrect: Boolean) -> Unit,
    onSubmitAnswer: (Contestant, Int, Int, Boolean) -> Unit,
    onNextAfterTeamA: () -> Unit,
    onBackToTeamA: () -> Unit,
    onNextAfterTeamB: () -> Unit,
    onFinishSection: () -> Unit
) {
    val cfg = state.sectionConfig ?: SectionDefaults.byId(1)
    val correctPts = cfg.correctPoints
    val wrongPts = cfg.wrongPenalty
    val penaltyText = if (wrongPts == 0) "0" else "$wrongPts"

    Column(
        modifier = Modifier
            .fillMaxSize()
            .widthIn(max = 720.dp)
            .verticalScroll(rememberScrollState())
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
                    text = "المحاور: ${state.completedAxisIds.size}/${state.axes.size}",
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = "5 محاور × سؤالين مختلفين (+$correctPts للصحيح، $penaltyText للخطأ لكل محور)",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(14.dp))

        when (state.step) {
            S1Step.PICK_AXIS -> {
                Text("اختر المحور (يختار رئيس الفريق رقم 1 أو 2):", style = MaterialTheme.typography.titleMedium)
                Spacer(modifier = Modifier.height(10.dp))
                if (state.axes.isEmpty()) {
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "لا توجد محاور بعد. أضف محاور وأسئلة للفقرة 1 من بنك الأسئلة.",
                            modifier = Modifier.padding(16.dp),
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        state.axes.forEachIndexed { idx, ax ->
                            val qCount = state.axisQuestionCounts[ax.id] ?: 0
                            val isDone = ax.id in state.completedAxisIds
                            Card(
                                onClick = { if (!isBusy) onSelectAxis(ax.id) },
                                border = BorderStroke(
                                    1.dp,
                                    if (isDone) SuccessGreen.copy(alpha = 0.6f)
                                    else MaterialTheme.colorScheme.outlineVariant
                                ),
                                colors = CardDefaults.cardColors(
                                    containerColor = if (isDone) {
                                        SuccessGreen.copy(alpha = 0.08f)
                                    } else {
                                        MaterialTheme.colorScheme.surface
                                    }
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("s1_axis_button_${ax.id}")
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 12.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        if (isDone) {
                                            Icon(
                                                imageVector = Icons.Filled.CheckCircle,
                                                contentDescription = "مكتمل",
                                                tint = SuccessGreen,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                        Text(
                                            text = "${idx + 1}. ${ax.name}",
                                            style = MaterialTheme.typography.titleMedium
                                        )
                                    }
                                    Surface(
                                        shape = MaterialTheme.shapes.small,
                                        color = MaterialTheme.colorScheme.surfaceVariant
                                    ) {
                                        Text(
                                            text = if (qCount >= 2) "$qCount أسئلة" else "$qCount أسئلة (أو شفهي)",
                                            style = MaterialTheme.typography.labelMedium,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                        )
                                    }
                                }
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
                Spacer(modifier = Modifier.height(16.dp))
                OutlinedButton(
                    onClick = onFinishSection,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("s1_finish_section_button")
                ) {
                    Text("إنهاء الفقرة ← $nextSectionLabel")
                }
            }

            S1Step.ANSWER_TEAM_A -> {
                val team = state.teamA ?: return@Column
                val question = state.teamAQuestion
                val currentAxisName = state.axes.firstOrNull { it.id == state.selectedAxisId }?.name ?: "المحور"

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "المحور: $currentAxisName",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold
                    )
                    TextButton(onClick = onResetAxis) {
                        Icon(
                            imageVector = Icons.Filled.Refresh,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("المحاور الـ 5")
                    }
                }

                if (!state.teamAAnsweredCurrentAxis && !state.isIndividualMode) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("اختيار رئيس الفريق:", style = MaterialTheme.typography.labelLarge)
                        FilterChip(
                            selected = state.selectedChoiceIndex == 0,
                            onClick = { onSelectQuestionChoice(0) },
                            label = { Text("سؤال رقم 1") },
                            modifier = Modifier.testTag("s1_choice_1")
                        )
                        FilterChip(
                            selected = state.selectedChoiceIndex == 1,
                            onClick = { onSelectQuestionChoice(1) },
                            label = { Text("سؤال رقم 2") },
                            modifier = Modifier.testTag("s1_choice_2")
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))
                if (state.isIndividualMode && question != null) {
                    TeamIndividualAnswerPanel(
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
                } else {
                    TeamCollectivePanel(
                        teamName = team.name,
                        teamColorHex = team.color,
                        teamPoints = team.totalPoints,
                        question = question,
                        alreadyAnswered = state.teamAAnsweredCurrentAxis,
                        correctPts = correctPts,
                        wrongPts = wrongPts,
                        isBusy = isBusy,
                        tagPrefix = "s1_team_a",
                        onDecision = { isCorrect ->
                            onSubmitTeamDecision(team.id, question?.id, isCorrect)
                        }
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    Button(
                        onClick = onNextAfterTeamA,
                        enabled = !isBusy,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("s1_next_team_b_button")
                    ) {
                        Text("التالي ← ${state.teamB?.name ?: "الفريق الثاني"}")
                    }
                }
            }

            S1Step.ANSWER_TEAM_B -> {
                val team = state.teamB ?: return@Column
                val question = state.teamBQuestion
                val currentAxisName = state.axes.firstOrNull { it.id == state.selectedAxisId }?.name ?: "المحور"

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "المحور: $currentAxisName",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold
                    )
                    TextButton(onClick = onResetAxis) {
                        Icon(
                            imageVector = Icons.Filled.Refresh,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("المحاور الـ 5")
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))

                if (state.isIndividualMode && question != null) {
                    TeamIndividualAnswerPanel(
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
                            Text("إنهاء الفقرة ← $nextSectionLabel")
                        }
                    }
                } else {
                    TeamCollectivePanel(
                        teamName = team.name,
                        teamColorHex = team.color,
                        teamPoints = team.totalPoints,
                        question = question,
                        alreadyAnswered = state.teamBAnsweredCurrentAxis,
                        correctPts = correctPts,
                        wrongPts = wrongPts,
                        isBusy = isBusy,
                        tagPrefix = "s1_team_b",
                        onDecision = { isCorrect ->
                            onSubmitTeamDecision(team.id, question?.id, isCorrect)
                        }
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = onResetAxis,
                            enabled = !isBusy,
                            modifier = Modifier
                                .weight(1f)
                                .height(50.dp)
                                .testTag("s1_next_theme_button")
                        ) {
                            Text("المحور التالي")
                        }
                        Button(
                            onClick = onFinishSection,
                            enabled = !isBusy,
                            modifier = Modifier
                                .weight(1.3f)
                                .height(50.dp)
                                .testTag("s1_finish_button")
                        ) {
                            Text("إنهاء الفقرة ← $nextSectionLabel")
                        }
                    }
                }
            }

            S1Step.DONE -> {
                Text("تم إكمال الفقرة 1", style = MaterialTheme.typography.titleLarge)
                Spacer(modifier = Modifier.height(16.dp))
                Button(
                    onClick = onFinishSection,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                ) {
                    Text("التالي ← $nextSectionLabel")
                }
            }
        }
    }
}

@Composable
private fun TeamCollectivePanel(
    teamName: String,
    teamColorHex: String,
    teamPoints: Int,
    question: Question?,
    alreadyAnswered: Boolean,
    correctPts: Int,
    wrongPts: Int,
    isBusy: Boolean,
    tagPrefix: String,
    onDecision: (Boolean) -> Unit
) {
    val accent = parseHexColor(teamColorHex, MaterialTheme.colorScheme.primary)
    Card(
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f)
        ),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.4f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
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
            if (question != null) {
                Text(
                    text = "السؤال: ${question.text}",
                    style = MaterialTheme.typography.bodyLarge
                )
                Text(
                    text = "الإجابة الصحيحة: ${question.answer}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.primary
                )
                QuestionExtrasBanner(question = question)
            } else {
                Text(
                    text = "لا يوجد سؤال مضاف لهذا المحور — يمكنك طرح السؤال شفهياً وتسجيل النتيجة مباشرة.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }

    Spacer(modifier = Modifier.height(14.dp))
    if (alreadyAnswered) {
        Surface(
            shape = MaterialTheme.shapes.medium,
            color = SuccessGreen.copy(alpha = 0.14f),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = SuccessGreen)
                Text("تم تسجيل إجابة $teamName لهذا المحور", color = SuccessGreen, fontWeight = FontWeight.Bold)
            }
        }
    } else {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Button(
                onClick = { onDecision(true) },
                enabled = !isBusy,
                colors = ButtonDefaults.buttonColors(containerColor = SuccessGreen),
                modifier = Modifier
                    .weight(1f)
                    .height(52.dp)
                    .testTag("${tagPrefix}_correct_button")
            ) {
                Icon(Icons.Filled.Check, contentDescription = null)
                Spacer(modifier = Modifier.width(6.dp))
                Text("إجابة صحيحة (+$correctPts)")
            }
            Button(
                onClick = { onDecision(false) },
                enabled = !isBusy,
                colors = ButtonDefaults.buttonColors(containerColor = ErrorCrimson),
                modifier = Modifier
                    .weight(1f)
                    .height(52.dp)
                    .testTag("${tagPrefix}_wrong_button")
            ) {
                Icon(Icons.Filled.Close, contentDescription = null)
                Spacer(modifier = Modifier.width(6.dp))
                val penLabel = if (wrongPts == 0) "0" else "$wrongPts"
                Text("إجابة خاطئة ($penLabel)")
            }
        }
    }
}

@Composable
private fun TeamIndividualAnswerPanel(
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
            Text(text = "السؤال: ${question.text}", style = MaterialTheme.typography.bodyLarge)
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
                    Text("تم", color = SuccessGreen, fontWeight = FontWeight.Bold)
                } else {
                    IconButton(
                        onClick = { onMark(contestant, true) },
                        enabled = !isBusy,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("s1_correct_button_${contestant.id}")
                    ) {
                        Icon(Icons.Filled.Check, contentDescription = "إجابة صحيحة", tint = SuccessGreen)
                    }
                    IconButton(
                        onClick = { onMark(contestant, false) },
                        enabled = !isBusy,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("s1_wrong_button_${contestant.id}")
                    ) {
                        Icon(Icons.Filled.Close, contentDescription = "إجابة خاطئة", tint = ErrorCrimson)
                    }
                }
            }
        }
    }
}
