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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.domain.model.Question
import com.example.domain.model.SectionDefaults
import com.example.presentation.screens.session.S5Team
import com.example.presentation.screens.session.Section5State
import com.example.presentation.theme.SuccessGreen

@Composable
fun Section5View(
    state: Section5State,
    isBusy: Boolean,
    nextSectionLabel: String = "التالية",
    onSelectContestant: (isTeamA: Boolean, contestantId: Int?) -> Unit,
    onSetAnswer: (Int, Boolean) -> Unit,
    onSubmitTeam: () -> Unit,
    onNext: () -> Unit
) {
    val cfg = state.sectionConfig ?: SectionDefaults.byId(5)
    Column(
        modifier = Modifier
            .fillMaxSize()
            .widthIn(max = 720.dp)
            .padding(16.dp)
    ) {
        Text(
            text = cfg.name,
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.primary
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = "${state.statements.size} أسئلة سرعة لمتسابق واحد من كل فريق (+${cfg.correctPoints} للصح بدون خصم)",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(10.dp))

        when (state.currentTeam) {
            S5Team.TEAM_A, S5Team.TEAM_B -> {
                val isTeamA = state.currentTeam == S5Team.TEAM_A
                val team = if (isTeamA) state.teamA else state.teamB
                val answers = if (isTeamA) state.teamAAnswers else state.teamBAnswers
                val teamContestants = if (isTeamA) state.teamAContestants else state.teamBContestants
                val selectedCid = if (isTeamA) state.selectedTeamAContestantId else state.selectedTeamBContestantId

                Text(
                    text = "الفريق: ${team?.name ?: ""}",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )

                if (teamContestants.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "متسابق السرعة المختار:",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        teamContestants.forEach { c ->
                            FilterChip(
                                selected = selectedCid == c.id,
                                onClick = { onSelectContestant(isTeamA, c.id) },
                                label = { Text("${c.displayNumber}. ${c.name}") }
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))

                if (state.statements.isEmpty()) {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant
                        )
                    ) {
                        Text(
                            text = "لا توجد عبارات صح/خطأ متاحة في بنك الأسئلة.",
                            modifier = Modifier.padding(16.dp),
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        itemsIndexed(state.statements, key = { _, item -> item.id }) { idx, statement ->
                            StatementRow(
                                index = idx + 1,
                                question = statement,
                                current = answers[statement.id],
                                isBusy = isBusy,
                                onSet = { correct -> onSetAnswer(statement.id, correct) }
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))
                val answeredCount = state.statements.count { it.id in answers }
                Button(
                    onClick = onSubmitTeam,
                    enabled = !isBusy &&
                        team != null &&
                        state.statements.isNotEmpty() &&
                        answeredCount == state.statements.size,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("s5_submit_team_button")
                ) {
                    Text(
                        "حفظ إجابات ${team?.name ?: ""} ($answeredCount/${state.statements.size})"
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                OutlinedButton(
                    onClick = onNext,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(46.dp)
                ) {
                    Text("تخطي / متابعة ← $nextSectionLabel")
                }
            }

            S5Team.DONE -> {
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
                        text = "✓ انتهت فقرة صح أم خطأ",
                        style = MaterialTheme.typography.titleLarge
                    )
                    Spacer(modifier = Modifier.height(20.dp))
                    Button(
                        onClick = onNext,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("s5_next_button")
                    ) {
                        Text("التالي ← $nextSectionLabel")
                    }
                }
            }
        }
    }
}

@Composable
private fun StatementRow(
    index: Int,
    question: Question,
    current: Boolean?,
    isBusy: Boolean,
    onSet: (Boolean) -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text("$index. ${question.text}", style = MaterialTheme.typography.bodyLarge)
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "الإجابة الصحيحة: ${question.answer}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                FilterChip(
                    selected = current == true,
                    onClick = { onSet(true) },
                    enabled = !isBusy,
                    label = { Text("✓ صحيح") },
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("s5_true_chip_${question.id}")
                )
                FilterChip(
                    selected = current == false,
                    onClick = { onSet(false) },
                    enabled = !isBusy,
                    label = { Text("✗ خطأ") },
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("s5_false_chip_${question.id}")
                )
            }
        }
    }
}
