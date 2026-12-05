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
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.domain.model.Question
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
    onSubmit: (Int, Int, Int, Boolean) -> Unit,
    onNext: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .widthIn(max = 720.dp)
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
    ) {
        Text(
            text = "الفقرة 3 — تخمين",
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.primary
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = "صحيح: +3 للفريق المجيب • خاطئ: نقل 3 نقاط للفريق الآخر",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(16.dp))

        when (state.step) {
            S3Step.ANSWER_TEAM_A -> {
                val teamA = state.teamA
                val teamB = state.teamB
                val question = state.teamAQuestion
                if (teamA == null || teamB == null || question == null) {
                    MissingQuestionsCard("لا توجد أسئلة متاحة للفقرة 3. أضف أسئلة من بنك الأسئلة.")
                } else {
                    TeamGuessPanel(
                        team = teamA,
                        question = question,
                        isBusy = isBusy,
                        tagPrefix = "s3_team_a",
                        onSubmit = { correct ->
                            onSubmit(teamA.id, teamB.id, question.id, correct)
                        }
                    )
                }
            }

            S3Step.ANSWER_TEAM_B -> {
                val teamA = state.teamA
                val teamB = state.teamB
                val question = state.teamBQuestion
                if (teamA == null || teamB == null || question == null) {
                    MissingQuestionsCard("لا توجد أسئلة متاحة للفقرة 3.")
                } else {
                    TeamGuessPanel(
                        team = teamB,
                        question = question,
                        isBusy = isBusy,
                        tagPrefix = "s3_team_b",
                        onSubmit = { correct ->
                            onSubmit(teamB.id, teamA.id, question.id, correct)
                        }
                    )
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
                        text = "✓ انتهت الفقرة 3",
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
                        Text("الفقرة 4 ←")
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
