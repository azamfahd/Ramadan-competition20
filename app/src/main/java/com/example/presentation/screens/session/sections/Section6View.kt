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
import androidx.compose.material3.Button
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
import com.example.domain.model.Team
import com.example.presentation.screens.session.Section6State
import com.example.presentation.theme.SuccessGreen

@Composable
fun Section6View(
    state: Section6State,
    isBusy: Boolean,
    onSetFirstTeam: (Team) -> Unit,
    onSetFirstCorrect: (Boolean) -> Unit,
    onSetSecondCorrect: (Boolean) -> Unit,
    onSubmit: () -> Unit,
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
            text = "الفقرة 6 — ترتيب",
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.primary
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = "أول صحيح: +6 • ثاني صحيح: +5 • خطأ: 0",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(16.dp))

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
                    text = "✓ انتهت الفقرة 6",
                    style = MaterialTheme.typography.titleLarge
                )
                Spacer(modifier = Modifier.height(20.dp))
                Button(
                    onClick = onNext,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("s6_next_button")
                ) {
                    Text("الفقرة 7 ←")
                }
            }
        } else {
            val question = state.question
            if (question != null) {
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.6f)
                    ),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text("السؤال: ${question.text}", style = MaterialTheme.typography.bodyLarge)
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "الإجابة الصحيحة: ${question.answer}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
            }

            Text("1. من سلّم أولاً؟", style = MaterialTheme.typography.titleMedium)
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                listOfNotNull(state.teamA, state.teamB).forEach { team ->
                    FilterChip(
                        selected = state.firstTeam?.id == team.id,
                        onClick = { onSetFirstTeam(team) },
                        enabled = !isBusy,
                        label = { Text(team.name) },
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("s6_first_team_${team.id}")
                    )
                }
            }
            Spacer(modifier = Modifier.height(14.dp))

            val secondTeam = when (state.firstTeam?.id) {
                state.teamA?.id -> state.teamB
                state.teamB?.id -> state.teamA
                else -> null
            }

            Text(
                text = if (state.firstTeam != null) {
                    "2. هل إجابة الأول (${state.firstTeam.name}) صحيحة؟"
                } else {
                    "2. هل إجابة الأول صحيحة؟"
                },
                style = MaterialTheme.typography.titleMedium
            )
            Spacer(modifier = Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                FilterChip(
                    selected = state.firstCorrect == true,
                    onClick = { onSetFirstCorrect(true) },
                    enabled = !isBusy,
                    label = { Text("✓ صحيح (+6)") },
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("s6_first_correct_true")
                )
                FilterChip(
                    selected = state.firstCorrect == false,
                    onClick = { onSetFirstCorrect(false) },
                    enabled = !isBusy,
                    label = { Text("✗ خطأ (0)") },
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("s6_first_correct_false")
                )
            }
            Spacer(modifier = Modifier.height(14.dp))

            Text(
                text = if (secondTeam != null) {
                    "3. هل إجابة الثاني (${secondTeam.name}) صحيحة؟"
                } else {
                    "3. هل إجابة الثاني صحيحة؟"
                },
                style = MaterialTheme.typography.titleMedium
            )
            Spacer(modifier = Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                FilterChip(
                    selected = state.secondCorrect == true,
                    onClick = { onSetSecondCorrect(true) },
                    enabled = !isBusy,
                    label = { Text("✓ صحيح (+5)") },
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("s6_second_correct_true")
                )
                FilterChip(
                    selected = state.secondCorrect == false,
                    onClick = { onSetSecondCorrect(false) },
                    enabled = !isBusy,
                    label = { Text("✗ خطأ (0)") },
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("s6_second_correct_false")
                )
            }

            Spacer(modifier = Modifier.height(24.dp))
            val canSubmit = !isBusy &&
                question != null &&
                state.teamA != null &&
                state.teamB != null &&
                state.firstTeam != null &&
                state.firstCorrect != null &&
                state.secondCorrect != null
            Button(
                onClick = onSubmit,
                enabled = canSubmit,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("s6_submit_button")
            ) {
                Text("تسجيل النتيجة")
            }
        }
    }
}
