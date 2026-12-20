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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Refresh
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.model.Contestant
import com.example.domain.model.Question
import com.example.domain.model.SectionDefaults
import com.example.presentation.common.components.ScoreBadge
import com.example.presentation.common.components.parseHexColor
import com.example.presentation.screens.session.S1ContestantPair
import com.example.presentation.screens.session.S1Step
import com.example.presentation.screens.session.Section1State
import com.example.presentation.theme.ErrorCrimson
import com.example.presentation.theme.SuccessGreen

@Composable
fun Section1View(
    state: Section1State,
    isBusy: Boolean,
    nextSectionLabel: String = "التالية",
    onSetStartingTeam: (isTeamB: Boolean) -> Unit,
    onFlipStartingTeam: () -> Unit,
    onSelectAxis: (Int) -> Unit,
    onSelectQuestionChoice: (Int) -> Unit,
    onClearQuestionChoice: () -> Unit,
    onSelectPair: (Int) -> Unit,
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
            text = if (state.isIndividualMode) {
                "وضع فردي متقابل: يختار كل متسابق رقم (1 أو 2) وينتقل السؤال الآخر لمقابله في الفريق الآخر (+$correctPts / $penaltyText)"
            } else {
                "يختار الفريق البادئ رقم (1 أو 2) وينتقل السؤال الآخر للفريق الثاني (+$correctPts / $penaltyText)"
            },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(12.dp))

        when (state.step) {
            S1Step.PICK_AXIS -> {
                StartingTeamDrawCard(
                    teamA = state.teamA,
                    teamB = state.teamB,
                    startingTeamIsB = state.startingTeamIsB,
                    onSelectStartingTeam = onSetStartingTeam,
                    onFlipCoin = onFlipStartingTeam
                )
                Spacer(modifier = Modifier.height(14.dp))
                Text(
                    text = "اختر المحور للبدء:",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(8.dp))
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
                            val starterIsB = if (idx % 2 == 0) state.startingTeamIsB else !state.startingTeamIsB
                            val starterName = if (starterIsB) state.teamB?.name else state.teamA?.name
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
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        if (isDone) {
                                            Icon(
                                                imageVector = Icons.Filled.CheckCircle,
                                                contentDescription = "مكتمل",
                                                tint = SuccessGreen,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                        Column {
                                            Text(
                                                text = "${idx + 1}. ${ax.name}",
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                            if (!isDone && !starterName.isNullOrBlank()) {
                                                Text(
                                                    text = "يبدأ: $starterName",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.primary
                                                )
                                            }
                                        }
                                    }
                                    Surface(
                                        shape = MaterialTheme.shapes.small,
                                        color = if (isDone) {
                                            SuccessGreen.copy(alpha = 0.16f)
                                        } else {
                                            MaterialTheme.colorScheme.primaryContainer
                                        }
                                    ) {
                                        Text(
                                            text = if (isDone) "مكتمل" else "$qCount أسئلة",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = if (isDone) SuccessGreen else MaterialTheme.colorScheme.onPrimaryContainer,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                    Button(
                        onClick = onFinishSection,
                        enabled = !isBusy,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("s1_skip_to_next_button")
                    ) {
                        Text("التالي ← $nextSectionLabel")
                    }
                }
            }

            S1Step.ANSWER_TEAM_A, S1Step.ANSWER_TEAM_B -> {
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
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(
                        onClick = onResetAxis,
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("المحاور")
                    }
                }

                if (state.isIndividualMode && state.activePair != null) {
                    IndividualHeadToHeadContent(
                        state = state,
                        pair = state.activePair,
                        correctPts = correctPts,
                        wrongPts = wrongPts,
                        isBusy = isBusy,
                        nextSectionLabel = nextSectionLabel,
                        onSelectPair = onSelectPair,
                        onSelectChoice = onSelectQuestionChoice,
                        onClearChoice = onClearQuestionChoice,
                        onMark = onSubmitAnswer,
                        onAdvanceToSecond = onNextAfterTeamA,
                        onBackToFirst = onBackToTeamA,
                        onResetAxis = onResetAxis,
                        onFinishSection = onFinishSection
                    )
                } else {
                    CollectivePairContent(
                        state = state,
                        correctPts = correctPts,
                        wrongPts = wrongPts,
                        isBusy = isBusy,
                        nextSectionLabel = nextSectionLabel,
                        onSelectChoice = onSelectQuestionChoice,
                        onClearChoice = onClearQuestionChoice,
                        onDecision = onSubmitTeamDecision,
                        onAdvanceToSecond = onNextAfterTeamA,
                        onBackToFirst = onBackToTeamA,
                        onResetAxis = onResetAxis,
                        onFinishSection = onFinishSection
                    )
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
private fun CollectivePairContent(
    state: Section1State,
    correctPts: Int,
    wrongPts: Int,
    isBusy: Boolean,
    nextSectionLabel: String,
    onSelectChoice: (Int) -> Unit,
    onClearChoice: () -> Unit,
    onDecision: (Int, Int?, Boolean) -> Unit,
    onAdvanceToSecond: () -> Unit,
    onBackToFirst: () -> Unit,
    onResetAxis: () -> Unit,
    onFinishSection: () -> Unit
) {
    val firstTeam = state.activeFirstTeam ?: state.teamA ?: return
    val secondTeam = state.activeSecondTeam ?: state.teamB ?: return
    val isSecond = state.isSecondTurnInAxis
    val activeTeam = if (isSecond) secondTeam else firstTeam
    val activeQuestion = state.currentActiveQuestion
    val activeAnswered = if (activeTeam.id == state.teamB?.id) {
        state.teamBAnsweredCurrentAxis
    } else {
        state.teamAAnsweredCurrentAxis
    }

    val badge1 = if (state.hasStartedSelection) {
        if (state.selectedChoiceIndex == 0) "اختاره: ${firstTeam.name}" else "لـ: ${secondTeam.name}"
    } else null
    val badge2 = if (state.hasStartedSelection) {
        if (state.selectedChoiceIndex == 1) "اختاره: ${firstTeam.name}" else "لـ: ${secondTeam.name}"
    } else null

    val displaySelectedIdx = when {
        !state.hasStartedSelection -> null
        isSecond -> 1 - state.selectedChoiceIndex
        else -> state.selectedChoiceIndex
    }

    val prompt = when {
        !state.hasStartedSelection -> "${firstTeam.name}: اختر رقم 1 أو رقم 2 لكشف سؤالك"
        isSecond -> "دور ${secondTeam.name} (السؤال رقم ${2 - state.selectedChoiceIndex})"
        else -> "دور ${firstTeam.name} (السؤال رقم ${state.selectedChoiceIndex + 1})"
    }

    Spacer(modifier = Modifier.height(6.dp))
    MysteryPickCards(
        promptText = prompt,
        selectedIndex = displaySelectedIdx,
        firstOwnerBadge = badge1,
        secondOwnerBadge = badge2,
        enabled = !isBusy && !isSecond && !activeAnswered,
        lockAfterPick = isSecond || activeAnswered,
        tagPrefix = "s1_choice_card",
        onPick = onSelectChoice
    )

    if (!state.hasStartedSelection) {
        Spacer(modifier = Modifier.height(12.dp))
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = "السؤال مخفي الآن على شاشتك وشاشة الجمهور حتى يختار ${firstTeam.name} رقمه (1 أو 2).",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(12.dp)
            )
        }
    } else {
        if (!isSecond && !activeAnswered) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                TextButton(onClick = onClearChoice, modifier = Modifier.heightIn(min = 48.dp)) {
                    Icon(Icons.AutoMirrored.Filled.Undo, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("إعادة الاختيار قبل الإجابة")
                }
            }
        } else {
            Spacer(modifier = Modifier.height(10.dp))
        }

        TeamCollectivePanel(
            teamName = activeTeam.name,
            teamColorHex = activeTeam.color,
            teamPoints = activeTeam.totalPoints,
            question = activeQuestion,
            alreadyAnswered = activeAnswered,
            correctPts = correctPts,
            wrongPts = wrongPts,
            isBusy = isBusy,
            tagPrefix = if (activeTeam.id == state.teamB?.id) "s1_team_b" else "s1_team_a",
            onDecision = { isCorrect -> onDecision(activeTeam.id, activeQuestion?.id, isCorrect) }
        )
    }

    Spacer(modifier = Modifier.height(14.dp))
    if (!isSecond) {
        Button(
            onClick = onAdvanceToSecond,
            enabled = !isBusy && state.hasStartedSelection,
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp)
                .testTag("s1_next_team_b_button")
        ) {
            Text("التالي ← ${secondTeam.name}")
        }
    } else {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                onClick = onBackToFirst,
                enabled = !isBusy,
                modifier = Modifier
                    .weight(0.9f)
                    .height(50.dp)
            ) {
                Text(firstTeam.name, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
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
                    .weight(1.2f)
                    .height(50.dp)
                    .testTag("s1_finish_button")
            ) {
                Text("إنهاء ← $nextSectionLabel", maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
private fun IndividualHeadToHeadContent(
    state: Section1State,
    pair: S1ContestantPair,
    correctPts: Int,
    wrongPts: Int,
    isBusy: Boolean,
    nextSectionLabel: String,
    onSelectPair: (Int) -> Unit,
    onSelectChoice: (Int) -> Unit,
    onClearChoice: () -> Unit,
    onMark: (Contestant, Int, Int, Boolean) -> Unit,
    onAdvanceToSecond: () -> Unit,
    onBackToFirst: () -> Unit,
    onResetAxis: () -> Unit,
    onFinishSection: () -> Unit
) {
    val isSecond = state.isSecondTurnInAxis
    val activeContestant = if (!isSecond) pair.firstContestant else pair.secondContestant
    val activeTeam = if (!isSecond) pair.firstTeam else pair.secondTeam
    val activeQuestion = if (!isSecond) pair.firstQuestion else pair.secondQuestion
    val activeAnswered = if (!isSecond) pair.firstAnswered else pair.secondAnswered

    val firstName = pair.firstContestant?.name ?: "بدون مقابل"
    val secondName = pair.secondContestant?.name ?: "بدون مقابل"
    val pickedIdx = pair.pickedChoiceIndex

    // Pair progress strip across ALL contestants
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        state.pairs.forEach { p ->
            val selected = p.pairIndex == state.activePairIndex
            FilterChip(
                selected = selected,
                onClick = { onSelectPair(p.pairIndex) },
                leadingIcon = if (p.isComplete) {
                    {
                        Icon(
                            imageVector = Icons.Filled.CheckCircle,
                            contentDescription = "مكتملة",
                            tint = SuccessGreen,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                } else null,
                label = { Text("مواجهة ${p.pairIndex + 1}") },
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("s1_pair_chip_${p.pairIndex}")
            )
        }
    }

    Spacer(modifier = Modifier.height(6.dp))
    // Head-to-head banner
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.4f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.weight(1f)
            ) {
                Icon(Icons.Filled.People, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Column {
                    Text(
                        text = "المواجهة ${pair.pairIndex + 1} من ${state.pairs.size}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "$firstName  ×  $secondName",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            if (state.allPairsComplete) {
                Surface(shape = RoundedCornerShape(8.dp), color = SuccessGreen.copy(alpha = 0.16f)) {
                    Text(
                        text = "اكتمل الكل",
                        style = MaterialTheme.typography.labelSmall,
                        color = SuccessGreen,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }
        }
    }

    Spacer(modifier = Modifier.height(10.dp))
    val badge1 = if (pickedIdx != null) {
        if (pickedIdx == 0) "اختاره: $firstName" else "لـ: $secondName"
    } else null
    val badge2 = if (pickedIdx != null) {
        if (pickedIdx == 1) "اختاره: $firstName" else "لـ: $secondName"
    } else null
    val displaySelectedIdx = when {
        pickedIdx == null -> null
        isSecond -> 1 - pickedIdx
        else -> pickedIdx
    }
    val prompt = when {
        pickedIdx == null -> "$firstName: اختر رقم 1 أو رقم 2 لكشف سؤالك"
        isSecond -> "دور $secondName (السؤال رقم ${2 - pickedIdx})"
        else -> "دور $firstName (السؤال رقم ${pickedIdx + 1})"
    }

    MysteryPickCards(
        promptText = prompt,
        selectedIndex = displaySelectedIdx,
        firstOwnerBadge = badge1,
        secondOwnerBadge = badge2,
        enabled = !isBusy && !isSecond && !activeAnswered,
        lockAfterPick = isSecond || activeAnswered,
        tagPrefix = "s1_pair_card",
        onPick = onSelectChoice
    )

    if (pickedIdx == null && !activeAnswered) {
        Spacer(modifier = Modifier.height(10.dp))
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = "بانتظار أن يختار $firstName الرقم (1 أو 2) — وسيُخصَّص السؤال المقابل تلقائياً لـ $secondName.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(12.dp)
            )
        }
    } else if (activeContestant != null && activeTeam != null) {
        if (!isSecond && !activeAnswered) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = onClearChoice, modifier = Modifier.heightIn(min = 48.dp)) {
                    Icon(Icons.AutoMirrored.Filled.Undo, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("إعادة الاختيار")
                }
            }
        } else {
            Spacer(modifier = Modifier.height(10.dp))
        }

        TeamCollectivePanel(
            teamName = "${activeContestant.displayNumber}. ${activeContestant.name} (${activeTeam.name})",
            teamColorHex = activeTeam.color,
            teamPoints = activeContestant.totalPoints,
            question = activeQuestion,
            alreadyAnswered = activeAnswered,
            correctPts = correctPts,
            wrongPts = wrongPts,
            isBusy = isBusy,
            tagPrefix = "s1_contestant_${activeContestant.id}",
            onDecision = { isCorrect ->
                val qId = activeQuestion?.id ?: -(state.selectedAxisId ?: 1)
                onMark(activeContestant, activeTeam.id, qId, isCorrect)
            }
        )
    }

    Spacer(modifier = Modifier.height(14.dp))
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (isSecond && pair.firstContestant != null) {
            OutlinedButton(
                onClick = onBackToFirst,
                enabled = !isBusy,
                modifier = Modifier
                    .weight(0.9f)
                    .height(50.dp)
            ) {
                Text("المتسابق 1")
            }
        } else if (!isSecond && pair.secondContestant != null && pickedIdx != null) {
            OutlinedButton(
                onClick = onAdvanceToSecond,
                enabled = !isBusy,
                modifier = Modifier
                    .weight(1f)
                    .height(50.dp)
                    .testTag("s1_next_team_b_button")
            ) {
                Text("التالي ← $secondName", maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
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
                .weight(1.2f)
                .height(50.dp)
                .testTag("s1_finish_button")
        ) {
            Text("إنهاء ← $nextSectionLabel", maxLines = 1, overflow = TextOverflow.Ellipsis)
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
                    text = teamName,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                ScoreBadge(points = teamPoints, accentColor = accent)
            }
            if (question != null) {
                Text(
                    text = "السؤال: ${question.text}",
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium
                )
                Text(
                    text = "الإجابة الصحيحة: ${question.answer}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold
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
                Text("تم تسجيل إجابة $teamName", color = SuccessGreen, fontWeight = FontWeight.Bold)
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
