package com.example.presentation.screens.contestants

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.di.appViewModel
import com.example.domain.model.Contestant
import com.example.presentation.common.components.AppTopBar
import com.example.presentation.common.components.ConfirmDialog
import com.example.presentation.common.components.EmptyState
import com.example.presentation.common.components.LoadingIndicator
import com.example.presentation.common.components.ScreenGuideCard
import com.example.presentation.common.components.ScreenHelpIconButton
import com.example.presentation.common.components.parseHexColor

@Composable
fun ContestantsScreen(
    teamId: Int,
    onBack: () -> Unit,
    onAddClick: () -> Unit,
    onEditClick: (Int) -> Unit,
    onEditTeamClick: () -> Unit,
    viewModel: ContestantsViewModel = appViewModel {
        ContestantsViewModel(
            teamId = teamId,
            getTeam = it.useCases.getTeam,
            getContestants = it.useCases.getContestants,
            deleteContestant = it.useCases.deleteContestant,
            setLeader = it.useCases.setLeader
        )
    }
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    var deletingContestant by remember { mutableStateOf<Contestant?>(null) }

    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            when (event) {
                is ContestantsEvent.Error -> snackbarHostState.showSnackbar(event.message)
                is ContestantsEvent.Info -> snackbarHostState.showSnackbar(event.message)
            }
        }
    }

    val teamColor = parseHexColor(state.team?.color, MaterialTheme.colorScheme.primary)

    Scaffold(
        topBar = {
            AppTopBar(
                title = state.team?.name ?: "المتسابقون",
                onBack = onBack,
                actions = {
                    ScreenHelpIconButton(
                        title = "إدارة متسابقي الفريق",
                        description = "يتكون كل فريق من 6 أو 7 متسابقين (بإجمالي 12–14 متسابقاً في المسابقة) مع رئيس واحد للفريق.",
                        bullets = listOf(
                            "اضغط أيقونة النجمة لتعيين رئيس الفريق المسؤول عن اختيار رقم (1 أو 2) في الفقرات الجماعية.",
                            "تُستخدم أرقام المتسابقين (1–14) لاختيار الأسئلة الفردية في الفقرة الثانية.",
                            "يملك كل متسابق رصيد نقاط فردياً يضاف بالتوازي مع نقاط فريقه."
                        ),
                        testTag = "contestants_help_button"
                    )
                    IconButton(
                        onClick = onEditTeamClick,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("contestants_edit_team_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Edit,
                            contentDescription = "تعديل الفريق"
                        )
                    }
                }
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = onAddClick,
                icon = { Icon(Icons.Filled.Add, contentDescription = null) },
                text = { Text("إضافة متسابق") },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.testTag("add_contestant_fab")
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            when {
                state.isLoading -> LoadingIndicator()
                state.contestants.isEmpty() -> EmptyState(
                    icon = Icons.Filled.PersonAdd,
                    title = "لا يوجد متسابقون",
                    subtitle = "اضغط على زر إضافة متسابق لتسجيل أعضاء الفريق"
                )
                else -> LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 680.dp),
                    contentPadding = PaddingValues(
                        start = 16.dp,
                        end = 16.dp,
                        top = 16.dp,
                        bottom = 88.dp
                    ),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    item {
                        val leaderName = state.contestants.firstOrNull { it.isLeader }?.name
                        ScreenGuideCard(
                            title = "عدد الأعضاء: ${state.contestants.size} / 7 (${if (leaderName != null) "القائد: $leaderName" else "يرجى تعيين قائد"})",
                            summary = "العدد المعتمد في الخطة 6 أو 7 متسابقين لكل فريق (12–14 إجمالاً)، بترقيم من 1 إلى 14.",
                            bullets = listOf(
                                "أيقونة النجمة تُعيّن رئيس الفريق الذي يختار رقم 1 أو 2 في المحاور الجماعية.",
                                "نقاط كل متسابق تُسجّل لحسابه الفردي وتُحتسب أيضاً لصالح الفريق."
                            )
                        )
                    }
                    items(state.contestants, key = { it.id }) { contestant ->
                        ContestantRowCard(
                            contestant = contestant,
                            teamColor = teamColor,
                            onClick = { onEditClick(contestant.id) },
                            onMakeLeader = { viewModel.makeLeader(contestant.id) },
                            onDeleteClick = { deletingContestant = contestant }
                        )
                    }
                }
            }
        }
    }

    deletingContestant?.let { target ->
        ConfirmDialog(
            title = "حذف المتسابق",
            message = "هل تريد حذف «${target.name}» من الفريق؟ لا يمكن حذف متسابق لديه نقاط مسجلة.",
            confirmText = "حذف",
            isDestructive = true,
            onConfirm = {
                viewModel.delete(target.id)
                deletingContestant = null
            },
            onDismiss = { deletingContestant = null }
        )
    }
}

@Composable
private fun ContestantRowCard(
    contestant: Contestant,
    teamColor: Color,
    onClick: () -> Unit,
    onMakeLeader: () -> Unit,
    onDeleteClick: () -> Unit
) {
    Card(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("contestant_card_${contestant.id}"),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(
            containerColor = if (contestant.isLeader) {
                MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f)
            } else {
                MaterialTheme.colorScheme.surface
            }
        ),
        border = if (contestant.isLeader) {
            BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.5f))
        } else {
            BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        },
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(teamColor.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = contestant.displayNumber.toString(),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = teamColor
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = contestant.name,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        if (contestant.isLeader) {
                            Surface(
                                shape = MaterialTheme.shapes.extraSmall,
                                color = MaterialTheme.colorScheme.secondary.copy(alpha = 0.18f)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Star,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.secondary,
                                        modifier = Modifier.size(13.dp)
                                    )
                                    Text(
                                        text = "قائد",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.secondary,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }
                    Text(
                        text = "${contestant.totalPoints} نقطة",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                if (!contestant.isLeader) {
                    IconButton(
                        onClick = onMakeLeader,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("make_leader_button_${contestant.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.StarOutline,
                            contentDescription = "تعيين ${contestant.name} كقائد",
                            tint = MaterialTheme.colorScheme.secondary
                        )
                    }
                }
                IconButton(
                    onClick = onDeleteClick,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("delete_contestant_button_${contestant.id}")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Delete,
                        contentDescription = "حذف ${contestant.name}",
                        tint = MaterialTheme.colorScheme.error
                    )
                }
            }
        }
    }
}
