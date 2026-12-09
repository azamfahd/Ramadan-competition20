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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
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
import com.example.domain.model.Team
import com.example.presentation.common.components.ScoreBadge
import com.example.presentation.common.components.parseHexColor
import com.example.presentation.screens.session.S3Step
import com.example.presentation.screens.session.Section3State
import com.example.presentation.theme.ErrorCrimson
import com.example.presentation.theme.SuccessGreen

@Composable
fun Section3View(
    state: Section3State,
    isBusy: Boolean,
    nextSectionLabel: String = "التالية",
    onToggleMode: () -> Unit,
    onSubmitContestantGuess: (Contestant, Int, Boolean) -> Unit,
    onSubmit: (Int, Int, Int, Boolean) -> Unit,
    onNext: () -> Unit
) {
    val cfg = state.sectionConfig ?: SectionDefaults.byId(3)
    Column(
        modifier = Modifier
            .fillMaxSize()
            .widthIn(max = 720.dp)
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
    ) {
        Text(
            text = cfg.name,
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.primary
        )
        Spacer(modifier = Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilterChip(
                selected = !state.useCollectiveMode,
                onClick = { if (state.useCollectiveMode) onToggleMode() },
                label = { Text("تخمين فردي (+1 فرد / +1 فريق)") },
                modifier = Modifier.testTag("s3_mode_individual")
            )
            FilterChip(
                selected = state.useCollectiveMode,
                onClick = { if (!state.useCollectiveMode) onToggleMode() },
                label = { Text("تخمين جماعي (+3 / نقل 3)") },
                modifier = Modifier.testTag("s3_mode_collective")
            )
        }
        Spacer(modifier = Modifier.height(12.dp))

        when (state.step) {
            S3Step.ANSWER_TEAM_A -> {
                val teamA = state.teamA
                val teamB = state.teamB
                val question = state.teamAQuestion
                if (teamA == null || teamB == null || question == null) {
                    MissingQuestionsCard("لا توجد أسئلة متاحة لفقرة التخمين. أضف أسئلة من بنك الأسئلة أو تخطَّ الفقرة.")
                } else if (state.useCollectiveMode) {
                    TeamGuessPanel(
                        team = teamA,
                        question = question,
                        isBusy = isBusy,
                        tagPrefix = "s3_team_a",
                        onSubmit = { correct ->
                            onSubmit(teamA.id, teamB.id, question.id, correct)
                        }
                    )
                } else {
                    IndividualGuessPanel(
                        team = teamA,
                        question = question,
                        contestants = state.teamAContestants,
                        answeredIds = state.answeredContestantIds,
                        correctPts = cfg.correctPoints.coerceAtLeast(1),
                        wrongPen = cfg.wrongPenalty,
                        isBusy = isBusy,
                        onMark = { c, ok -> onSubmitContestantGuess(c, question.id, ok) }
                    )
                }
                Spacer(modifier = Modifier.height(16.dp))
                OutlinedButton(
                    onClick = onNext,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("s3_skip_button")
                ) {
                    Text("إنهاء الفقرة ← $nextSectionLabel")
                }
            }

            S3Step.ANSWER_TEAM_B -> {
                val teamA = state.teamA
                val teamB = state.teamB
                val question = state.teamBQuestion
                if (teamA == null || teamB == null || question == null) {
                    MissingQuestionsCard("لا توجد أسئلة متاحة لفقرة التخمين.")
                } else if (state.useCollectiveMode) {
                    TeamGuessPanel(
                        team = teamB,
                        question = question,
                        isBusy = isBusy,
                        tagPrefix = "s3_team_b",
                        onSubmit = { correct ->
                            onSubmit(teamB.id, teamA.id, question.id, correct)
                        }
                    )
                } else {
                    IndividualGuessPanel(
                        team = teamB,
                        question = question,
                        contestants = state.teamBContestants,
                        answeredIds = state.answeredContestantIds,
                        correctPts = cfg.correctPoints.coerceAtLeast(1),
                        wrongPen = cfg.wrongPenalty,
                        isBusy = isBusy,
                        onMark = { c, ok -> onSubmitContestantGuess(c, question.id, ok) }
                    )
                }
                Spacer(modifier = Modifier.height(16.dp))
                OutlinedButton(
                    onClick = onNext,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("s3_skip_button")
                ) {
                    Text("إنهاء الفقرة ← $nextSectionLabel")
                }
            }

            S3Step.DONE -> {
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
                        text = "✓ انتهت فقرة التخمين",
                        style = MaterialTheme.typography.titleLarge
                    )
                    Spacer(modifier = Modifier.height(20.dp))
                    Button(
                        onClick = onNext,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("s3_next_button")
                    ) {
                        Text("التالي ← $nextSectionLabel")
                    }
                }
            }
        }
    }
}

@Composable
private fun IndividualGuessPanel(
    team: Team,
    question: Question,
    contestants: List<Contestant>,
    answeredIds: Set<Int>,
    correctPts: Int,
    wrongPen: Int,
    isBusy: Boolean,
    onMark: (Contestant, Boolean) -> Unit
) {
    val accent = parseHexColor(team.color, MaterialTheme.colorScheme.primary)
    Card(
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.6f)
        ),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.35f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "سؤال التخمين — ${team.name}",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                ScoreBadge(points = team.totalPoints, accentColor = accent)
            }
            Spacer(modifier = Modifier.height(10.dp))
            Text(text = question.text, style = MaterialTheme.typography.bodyLarge)
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "الإجابة الصحيحة: ${question.answer}",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.primary
            )
            QuestionExtrasBanner(question = question, modifier = Modifier.padding(top = 8.dp))
        }
    }
    Spacer(modifier = Modifier.height(12.dp))
    contestants.forEach { c ->
        val answered = c.id in answeredIds
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp),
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
                    Text("${c.displayNumber}. ${c.name}", style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = "+$correctPts للمتسابق والفريق • ${if (wrongPen == 0) "0 خطأ" else "$wrongPen خطأ"}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (answered) {
                    Text("تم", color = SuccessGreen, fontWeight = FontWeight.Bold)
                } else {
                    IconButton(
                        onClick = { onMark(c, true) },
                        enabled = !isBusy,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("s3_guess_correct_${c.id}")
                    ) {
                        Icon(Icons.Filled.Check, contentDescription = "تخمين صحيح", tint = SuccessGreen)
                    }
                    IconButton(
                        onClick = { onMark(c, false) },
                        enabled = !isBusy,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("s3_guess_wrong_${c.id}")
                    ) {
                        Icon(Icons.Filled.Close, contentDescription = "لم يصب", tint = ErrorCrimson)
                    }
                }
            }
        }
    }
}

@Composable
private fun TeamGuessPanel(
    team: Team,
    question: Question,
    isBusy: Boolean,
    tagPrefix: String,
    onSubmit: (Boolean) -> Unit
) {
    val accent = parseHexColor(team.color, MaterialTheme.colorScheme.primary)
    Card(
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.6f)
        ),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.35f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "الفريق: ${team.name}",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                ScoreBadge(points = team.totalPoints, accentColor = accent)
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
    Spacer(modifier = Modifier.height(20.dp))
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Button(
            onClick = { onSubmit(true) },
            enabled = !isBusy,
            colors = ButtonDefaults.buttonColors(containerColor = SuccessGreen),
            modifier = Modifier
                .weight(1f)
                .height(52.dp)
                .testTag("${tagPrefix}_correct_button")
        ) {
            Icon(Icons.Filled.Check, contentDescription = null)
            Spacer(modifier = Modifier.width(6.dp))
            Text("صحيح (+3)")
        }
        Button(
            onClick = { onSubmit(false) },
            enabled = !isBusy,
            colors = ButtonDefaults.buttonColors(containerColor = ErrorCrimson),
            modifier = Modifier
                .weight(1f)
                .height(52.dp)
                .testTag("${tagPrefix}_wrong_button")
        ) {
            Icon(Icons.Filled.Close, contentDescription = null)
            Spacer(modifier = Modifier.width(6.dp))
            Text("خاطئ (نقل 3)")
        }
    }
}

@Composable
private fun MissingQuestionsCard(message: String) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Text(
            text = message,
            modifier = Modifier.padding(16.dp),
            style = MaterialTheme.typography.bodyMedium
        )
    }
}
