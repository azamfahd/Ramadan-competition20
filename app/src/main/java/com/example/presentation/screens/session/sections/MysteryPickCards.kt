package com.example.presentation.screens.session.sections

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.filled.Casino
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.model.Team
import com.example.presentation.common.components.parseHexColor
import com.example.presentation.theme.SuccessGreen

/**
 * Compact, celebratory starting-team selector with an instant random draw (قرعة).
 */
@Composable
fun StartingTeamDrawCard(
    teamA: Team?,
    teamB: Team?,
    startingTeamIsB: Boolean,
    onSelectStartingTeam: (isTeamB: Boolean) -> Unit,
    onFlipCoin: () -> Unit,
    modifier: Modifier = Modifier
) {
    val teamAName = teamA?.name ?: "الفريق الأول"
    val teamBName = teamB?.name ?: "الفريق الثاني"
    val teamAColor = parseHexColor(teamA?.color, MaterialTheme.colorScheme.primary)
    val teamBColor = parseHexColor(teamB?.color, MaterialTheme.colorScheme.secondary)

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.42f)
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.45f)),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.SwapHoriz,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = "من يبدأ الاختيار أولاً؟",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                }
                FilledTonalButton(
                    onClick = onFlipCoin,
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = MaterialTheme.colorScheme.secondary.copy(alpha = 0.2f),
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                    ),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("starting_team_draw_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Casino,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("قرعة عشوائية", fontWeight = FontWeight.Bold)
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = !startingTeamIsB,
                    onClick = { onSelectStartingTeam(false) },
                    label = {
                        Text(
                            text = if (!startingTeamIsB) "يبدأ: $teamAName" else teamAName,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            fontWeight = if (!startingTeamIsB) FontWeight.Bold else FontWeight.Normal,
                            color = if (!startingTeamIsB) teamAColor else MaterialTheme.colorScheme.onSurface
                        )
                    },
                    leadingIcon = if (!startingTeamIsB) {
                        {
                            Icon(
                                imageVector = Icons.Filled.CheckCircle,
                                contentDescription = null,
                                tint = teamAColor,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    } else null,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("starting_team_a_chip")
                )
                FilterChip(
                    selected = startingTeamIsB,
                    onClick = { onSelectStartingTeam(true) },
                    label = {
                        Text(
                            text = if (startingTeamIsB) "يبدأ: $teamBName" else teamBName,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            fontWeight = if (startingTeamIsB) FontWeight.Bold else FontWeight.Normal,
                            color = if (startingTeamIsB) teamBColor else MaterialTheme.colorScheme.onSurface
                        )
                    },
                    leadingIcon = if (startingTeamIsB) {
                        {
                            Icon(
                                imageVector = Icons.Filled.CheckCircle,
                                contentDescription = null,
                                tint = teamBColor,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    } else null,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("starting_team_b_chip")
                )
            }
            Text(
                text = "يتبادل الفريقان البداية تلقائياً في كل محور/جولة جديدة.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

/**
 * Large, stage-ready blind mystery pick cards (رقم 1 / رقم 2).
 * Keeps question text hidden until the active team or contestant picks a number.
 */
@Composable
fun MysteryPickCards(
    promptText: String,
    selectedIndex: Int?,
    firstOwnerBadge: String? = null,
    secondOwnerBadge: String? = null,
    enabled: Boolean = true,
    lockAfterPick: Boolean = false,
    tagPrefix: String = "mystery_card",
    onPick: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = promptText,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.fillMaxWidth(),
            textAlign = TextAlign.Center
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            listOf(0 to "1", 1 to "2").forEach { (idx, numeral) ->
                val isSelected = selectedIndex == idx
                val isOther = selectedIndex != null && selectedIndex != idx
                val ownerBadge = if (idx == 0) firstOwnerBadge else secondOwnerBadge

                val scale by animateFloatAsState(
                    targetValue = if (isSelected) 1.02f else 1f,
                    animationSpec = spring(stiffness = 380f),
                    label = "card_scale_$idx"
                )
                val borderColor by animateColorAsState(
                    targetValue = when {
                        isSelected -> MaterialTheme.colorScheme.secondary
                        isOther -> MaterialTheme.colorScheme.outlineVariant
                        else -> MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
                    },
                    label = "card_border_$idx"
                )
                val bgBrush = when {
                    isSelected -> Brush.verticalGradient(
                        listOf(
                            MaterialTheme.colorScheme.primary,
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.84f)
                        )
                    )
                    isOther -> Brush.verticalGradient(
                        listOf(
                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                        )
                    )
                    else -> Brush.verticalGradient(
                        listOf(
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.9f),
                            MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f)
                        )
                    )
                }
                val contentColor: Color = when {
                    isSelected -> MaterialTheme.colorScheme.onPrimary
                    isOther -> MaterialTheme.colorScheme.onSurfaceVariant
                    else -> MaterialTheme.colorScheme.onPrimaryContainer
                }
                val canClick = enabled && (!lockAfterPick || selectedIndex == null)

                Surface(
                    shape = RoundedCornerShape(20.dp),
                    border = BorderStroke(if (isSelected) 2.5.dp else 1.5.dp, borderColor),
                    shadowElevation = if (isSelected) 6.dp else if (isOther) 0.dp else 2.dp,
                    color = Color.Transparent,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 136.dp)
                        .scale(scale)
                        .clip(RoundedCornerShape(20.dp))
                        .clickable(enabled = canClick) { onPick(idx) }
                        .testTag("${tagPrefix}_$numeral")
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(bgBrush)
                            .padding(horizontal = 12.dp, vertical = 16.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(52.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (isSelected) {
                                            MaterialTheme.colorScheme.secondary.copy(alpha = 0.28f)
                                        } else {
                                            MaterialTheme.colorScheme.surface.copy(alpha = 0.75f)
                                        }
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = numeral,
                                    fontSize = 26.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = if (isSelected) Color.White else MaterialTheme.colorScheme.primary
                                )
                            }

                            Text(
                                text = "السؤال رقم $numeral",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = contentColor
                            )

                            if (!ownerBadge.isNullOrBlank()) {
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (isSelected) {
                                        SuccessGreen.copy(alpha = 0.28f)
                                    } else {
                                        MaterialTheme.colorScheme.surface.copy(alpha = 0.8f)
                                    }
                                ) {
                                    Text(
                                        text = ownerBadge,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isSelected) Color.White else MaterialTheme.colorScheme.primary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                            } else {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = if (isSelected) Icons.Filled.LockOpen else Icons.AutoMirrored.Filled.HelpOutline,
                                        contentDescription = null,
                                        tint = contentColor.copy(alpha = 0.85f),
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        text = if (isSelected) "مكشوف الآن" else "اضغط للكشف",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = contentColor.copy(alpha = 0.85f)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
