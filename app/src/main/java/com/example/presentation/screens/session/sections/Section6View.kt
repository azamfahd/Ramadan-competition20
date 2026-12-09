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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.domain.model.SectionDefaults
import com.example.domain.model.Team
import com.example.presentation.screens.session.Section6State
import com.example.presentation.theme.SuccessGreen

@Composable
fun Section6View(
    state: Section6State,
    isBusy: Boolean,
    nextSectionLabel: String = "التالية",
    onSetFirstTeam: (Team) -> Unit,
    onSetTeamPoints: (isFirst: Boolean, points: Int) -> Unit,
    onSetFirstBonus: (Boolean) -> Unit,
    onSubmit: () -> Unit,
    onNext: () -> Unit
) {
    val cfg = state.sectionConfig ?: SectionDefaults.byId(6)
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
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = "10 عناصر مخربطة على الورقة • النقاط حسب الإجابات الصحيحة (0–5) و+1 أسبقية للورقة الأولى إن أجابت الكل صح",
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
                    text = "✓ انتهت فقرة الترتيب",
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
                    Text("التالي ← $nextSectionLabel")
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
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("السؤال: ${question.text}", style = MaterialTheme.typography.bodyLarge)
                        if (question.options.isNotEmpty()) {
                            Text(
                                text = "العناصر (${question.options.size}): ${question.options.joinToString(" • ")}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Text(
                            text = "الترتيب الصحيح: ${question.answer}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
                Spacer(modifier = Modifier.height(14.dp))
            }

            Text("1. من سلّم الورقة أولاً؟", style = MaterialTheme.typography.titleMedium)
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

            val firstTeam = state.firstTeam ?: state.teamA
            val secondTeam = when (firstTeam?.id) {
                state.teamA?.id -> state.teamB
                state.teamB?.id -> state.teamA
                else -> state.teamB
            }

            Text(
                text = "2. نقاط الورقة الأولى (${firstTeam?.name ?: "الأول"}):",
                style = MaterialTheme.typography.titleMedium
            )
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                (0..5).forEach { pts ->
                    FilterChip(
                        selected = state.firstTeamPoints == pts,
                        onClick = { onSetTeamPoints(true, pts) },
                        enabled = !isBusy,
                        label = { Text("$pts نقاط") },
                        modifier = Modifier.testTag("s6_first_pts_$pts")
                    )
                }
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(top = 4.dp)
            ) {
                Checkbox(
                    checked = state.firstTeamAllCorrectBonus,
                    onCheckedChange = { onSetFirstBonus(it) },
                    enabled = !isBusy && state.firstTeamPoints == 5
                )
                Text(
                    text = "أجاب الكل صح (+1 مكافأة أسبقية = ${state.firstTeamPoints + if (state.firstTeamAllCorrectBonus) 1 else 0} نقاط)",
                    style = MaterialTheme.typography.bodySmall
                )
            }

            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = "3. نقاط الورقة الثانية (${secondTeam?.name ?: "الثاني"}):",
                style = MaterialTheme.typography.titleMedium
            )
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                (0..5).forEach { pts ->
                    FilterChip(
                        selected = state.secondTeamPoints == pts,
                        onClick = { onSetTeamPoints(false, pts) },
                        enabled = !isBusy,
                        label = { Text("$pts نقاط") },
                        modifier = Modifier.testTag("s6_second_pts_$pts")
                    )
                }
            }

            val firstTotal = state.firstTeamPoints + if (state.firstTeamAllCorrectBonus) 1 else 0
            Surface(
                shape = MaterialTheme.shapes.small,
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 12.dp)
            ) {
                Text(
                    text = "الملخص: ${firstTeam?.name ?: "الأول"} (+$firstTotal) • ${secondTeam?.name ?: "الثاني"} (+${state.secondTeamPoints})",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(12.dp)
                )
            }

            val canSubmit = !isBusy && state.teamA != null && state.teamB != null && firstTeam != null
            Button(
                onClick = onSubmit,
                enabled = canSubmit,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("s6_submit_button")
            ) {
                Text("اعتماد نقاط الترتيب")
            }
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedButton(
                onClick = onNext,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
            ) {
                Text("تخطي / متابعة ← $nextSectionLabel")
            }
        }
    }
}
