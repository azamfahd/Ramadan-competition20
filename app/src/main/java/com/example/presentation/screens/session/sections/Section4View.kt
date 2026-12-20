package com.example.presentation.screens.session.sections

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.model.Question
import com.example.domain.model.SectionDefaults
import com.example.domain.model.Team
import com.example.presentation.common.components.ScoreBadge
import com.example.presentation.common.components.parseHexColor
import com.example.presentation.screens.session.Section4State
import com.example.presentation.theme.ErrorCrimson
import com.example.presentation.theme.SuccessGreen

@Composable
fun Section4View(
    state: Section4State,
    isBusy: Boolean,
    nextSectionLabel: String = "التالية",
    onSelectTopic: (String) -> Unit,
    onSelectPairCard: (Int) -> Unit,
    onSelectQuestion: (Question) -> Unit,
    onSelectTeam: (Team) -> Unit,
    onSkipQuestion: () -> Unit,
    onSubmit: (Boolean) -> Unit,
    onNext: () -> Unit
) {
    val cfg = state.sectionConfig ?: SectionDefaults.byId(4)
    val correctPts = cfg.correctPoints.coerceAtLeast(1)
    val wrongPen = cfg.wrongPenalty
    val topics = listOf("الكل", "إسلاميات", "تاريخ", "منوعات")
    val filteredQuestions = if (state.selectedTopic == "الكل") {
        state.questions
    } else {
        state.questions.filter { it.category.contains(state.selectedTopic) }
            .ifEmpty { state.questions }
    }
    var showBankList by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .widthIn(max = 720.dp)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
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
                        text = "جولات: ${state.roundsCount}",
                        style = MaterialTheme.typography.labelLarge,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "عند الإجابة الصحيحة (+$correctPts) تنتقل البطاقات للفريق الآخر • عند الخطأ ($wrongPen) يتحوّل نفس السؤال للفريق الآخر",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        // Topic Filter Chips
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                topics.forEach { topic ->
                    FilterChip(
                        selected = state.selectedTopic == topic,
                        onClick = { onSelectTopic(topic) },
                        label = { Text(topic) },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("s4_topic_chip_$topic")
                    )
                }
            }
        }

        // Team Turn Chips
        item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("الدور الحالي:", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    state.teams.forEach { team ->
                        val accent = parseHexColor(team.color, MaterialTheme.colorScheme.primary)
                        val selected = state.selectedTeam?.id == team.id
                        FilterChip(
                            selected = selected,
                            onClick = { onSelectTeam(team) },
                            enabled = !isBusy,
                            label = {
                                Text(
                                    text = if (selected) "الدور: ${team.name}" else team.name,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                    color = if (selected) accent else MaterialTheme.colorScheme.onSurface
                                )
                            },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("s4_team_chip_${team.id}")
                        )
                    }
                }
            }
        }

        if (!state.lastTurnMessage.isNullOrBlank()) {
            item {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = state.lastTurnMessage,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                    )
                }
            }
        }

        // Big Blind Mystery Cards (رقم 1 / رقم 2)
        if (state.pairQuestions.isNotEmpty()) {
            item {
                val activeTeamName = state.selectedTeam?.name ?: "الفريق الحالي"
                val cardPrompt = when {
                    state.isQuestionTransferred -> "سؤال محوّل إلى $activeTeamName (محاولة ${state.transferAttempts + 1})"
                    state.selectedQuestion == null -> "$activeTeamName: اختر رقم 1 أو رقم 2 لكشف سؤالك"
                    else -> "السؤال المكشوف لـ $activeTeamName"
                }
                MysteryPickCards(
                    promptText = cardPrompt,
                    selectedIndex = state.selectedPairIndex,
                    firstOwnerBadge = if (state.selectedPairIndex == 0) {
                        if (state.isQuestionTransferred) "محوّل إلى: $activeTeamName" else "اختاره: $activeTeamName"
                    } else null,
                    secondOwnerBadge = if (state.selectedPairIndex == 1) {
                        if (state.isQuestionTransferred) "محوّل إلى: $activeTeamName" else "اختاره: $activeTeamName"
                    } else null,
                    enabled = !isBusy && !state.isQuestionTransferred,
                    lockAfterPick = state.isQuestionTransferred,
                    tagPrefix = "s4_choice_card",
                    onPick = { idx ->
                        if (idx in state.pairQuestions.indices) {
                            onSelectPairCard(idx)
                        } else {
                            onSelectPairCard(0)
                        }
                    }
                )
            }
        }

        // Revealed Question Card
        state.selectedQuestion?.let { q ->
            item {
                val activeTeam = state.selectedTeam
                val accent = parseHexColor(activeTeam?.color, MaterialTheme.colorScheme.primary)
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                    ),
                    border = BorderStroke(1.5.dp, accent.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${activeTeam?.name ?: "الفريق"} • ${q.category}",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            if (activeTeam != null) {
                                ScoreBadge(points = activeTeam.totalPoints, accentColor = accent)
                            }
                        }
                        Text(q.text, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                        Text(
                            text = "الإجابة: ${q.answer}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.SemiBold
                        )
                        QuestionExtrasBanner(question = q)
                    }
                }
            }
        } ?: item {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = if (filteredQuestions.isEmpty()) {
                        "لا توجد أسئلة متاحة في بنك الأسئلة لهذه الفقرة."
                    } else {
                        "السؤال مخفي على شاشتك وشاشة الجمهور حتى يختار الفريق رقماً (1 أو 2)."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(12.dp)
                )
            }
        }

        // Action Buttons (Auto-switches turn on BOTH correct and wrong!)
        item {
            val canSubmit = !isBusy && state.selectedTeam != null && state.selectedQuestion != null
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = { onSubmit(true) },
                        enabled = canSubmit,
                        colors = ButtonDefaults.buttonColors(containerColor = SuccessGreen),
                        modifier = Modifier
                            .weight(1f)
                            .height(52.dp)
                            .testTag("s4_correct_button")
                    ) {
                        Icon(Icons.Filled.Check, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("صحيح (+$correctPts)")
                    }
                    Button(
                        onClick = { onSubmit(false) },
                        enabled = canSubmit,
                        colors = ButtonDefaults.buttonColors(containerColor = ErrorCrimson),
                        modifier = Modifier
                            .weight(1f)
                            .height(52.dp)
                            .testTag("s4_wrong_button")
                    ) {
                        Icon(Icons.Filled.Close, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("خطأ ($wrongPen ويتحول السؤال)")
                    }
                }
                if (state.selectedQuestion != null) {
                    TextButton(
                        onClick = onSkipQuestion,
                        enabled = !isBusy,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("s4_skip_question_button")
                    ) {
                        Text("سؤال جديد (إنهاء السؤال الحالي وتجهيز 1 و2)")
                    }
                }
                OutlinedButton(
                    onClick = onNext,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("s4_next_button")
                ) {
                    Text("إنهاء الفقرة ← $nextSectionLabel")
                }
            }
        }

        // Optional Expandable Manual Question Picker for Host
        if (filteredQuestions.isNotEmpty()) {
            item {
                TextButton(
                    onClick = { showBankList = !showBankList },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                ) {
                    Icon(
                        imageVector = if (showBankList) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        if (showBankList) "إخفاء قائمة الأسئلة اليدوية"
                        else "اختيار سؤال محدد يدوياً من القائمة (${filteredQuestions.size})"
                    )
                }
            }
            if (showBankList) {
                itemsIndexed(filteredQuestions, key = { _, q -> q.id }) { idx, q ->
                    val selected = state.selectedQuestion?.id == q.id
                    Card(
                        onClick = { onSelectQuestion(q) },
                        colors = CardDefaults.cardColors(
                            containerColor = if (selected) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surface
                            }
                        ),
                        border = BorderStroke(
                            width = if (selected) 2.dp else 1.dp,
                            color = if (selected) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.outlineVariant
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("s4_question_card_${q.id}")
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "سؤال #${idx + 1} • ${q.category}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                if (q.isUsed) {
                                    Text("مُستخدم", style = MaterialTheme.typography.labelSmall)
                                }
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = q.text,
                                style = MaterialTheme.typography.bodyMedium,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}
