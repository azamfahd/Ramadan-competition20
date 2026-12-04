package com.example.presentation.screens.session

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.di.appViewModel
import com.example.presentation.common.components.ConfirmDialog
import com.example.presentation.common.components.EmptyState
import com.example.presentation.common.components.LoadingIndicator
import com.example.presentation.common.components.parseHexColor
import com.example.presentation.screens.session.sections.PlaceholderSection
import com.example.presentation.screens.session.sections.Section1View
import com.example.presentation.screens.session.sections.Section2View
import com.example.presentation.screens.session.sections.Section3View
import com.example.presentation.screens.session.sections.Section4View
import com.example.presentation.screens.session.sections.Section5View
import com.example.presentation.screens.session.sections.Section6View

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SessionWizardScreen(
    dayId: Int,
    onBackClick: () -> Unit,
    onFinishDay: (Int) -> Unit,
    viewModel: SessionWizardViewModel = appViewModel {
        SessionWizardViewModel(
            dayId = dayId,
            getDay = it.useCases.getDay,
            getSections = it.useCases.getSections,
            getTeams = it.useCases.getTeams,
            getContestants = it.useCases.getContestants,
            getAxes = it.useCases.getAxes,
            getQuestions = it.useCases.getQuestions,
            getAnswersForDay = it.useCases.getAnswersForDay,
            startDay = it.useCases.startDay,
            updateCurrentSection = it.useCases.updateCurrentSection,
            updateSessionAxis = it.useCases.updateSessionAxis,
            submitSessionAnswer = it.useCases.submitSessionAnswer,
            submitSection3 = it.useCases.submitSection3,
            submitSection4 = it.useCases.submitSection4,
            submitSection5 = it.useCases.submitSection5,
            submitSection6 = it.useCases.submitSection6,
            undoLastAnswer = it.useCases.undoLastAnswer
        )
    }
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    var showUndoDialog by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            when (event) {
                is WizardEvent.Error -> snackbarHostState.showSnackbar(event.message)
                is WizardEvent.Info -> snackbarHostState.showSnackbar(event.message)
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "يوم ${state.dayId} — الفقرة ${state.currentSection}/${state.totalSections}",
                            style = MaterialTheme.typography.titleMedium
                        )
                        LinearProgressIndicator(
                            progress = { state.currentSection / state.totalSections.toFloat() },
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 4.dp)
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBackClick,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("wizard_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "رجوع"
                        )
                    }
                },
                actions = {
                    IconButton(
                        onClick = { showUndoDialog = true },
                        enabled = state.hasAnswersToUndo && !state.isBusy,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("wizard_undo_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Undo,
                            contentDescription = "تراجع عن آخر إجابة"
                        )
                    }
                }
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            if (state.teams.isNotEmpty()) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        state.teams.take(2).forEach { team ->
                            val color = parseHexColor(team.color, MaterialTheme.colorScheme.primary)
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = team.name,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = color
                                )
                                Text(
                                    text = "${team.totalPoints}",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.TopCenter
            ) {
                if (state.isLoading) {
                    LoadingIndicator()
                } else {
                    when (state.currentSection) {
                        1 -> if (state.section1.axes.isEmpty()) {
                            EmptyState(
                                icon = Icons.Filled.Info,
                                title = "لا توجد أسئلة للفقرة 1",
                                subtitle = "أضف أسئلة للفقرة 1 من بنك الأسئلة أولًا، أو تخطَّ هذه الفقرة.",
                                actionText = "تخطي الفقرة",
                                onAction = viewModel::nextSection
                            )
                        } else {
                            Section1View(
                                state = state.section1,
                                isBusy = state.isBusy,
                                onSelectAxis = viewModel::selectAxis,
                                onResetAxis = viewModel::resetAxisSelection,
                                onSubmitAnswer = viewModel::submitSection1Answer,
                                onNextAfterTeamA = viewModel::nextAfterTeamA,
                                onBackToTeamA = viewModel::backToTeamA,
                                onNextAfterTeamB = viewModel::nextAfterTeamB
                            )
                        }
                        2 -> Section2View(
                            state = state.section2,
                            isBusy = state.isBusy,
                            onPickContestant = viewModel::pickSection2Contestant,
                            onPickQuestion = viewModel::pickSection2Question,
                            onSubmitAnswer = viewModel::submitSection2Answer,
                            onCancel = viewModel::cancelSection2Current,
                            onFinish = viewModel::finishSection2
                        )
                        3 -> Section3View(
                            state = state.section3,
                            isBusy = state.isBusy,
                            onSubmit = viewModel::submitSection3Answer,
                            onNext = viewModel::finishSection3
                        )
                        4 -> Section4View(
                            state = state.section4,
                            isBusy = state.isBusy,
                            onSelectQuestion = viewModel::selectSection4Question,
                            onSelectTeam = viewModel::selectSection4Team,
                            onSubmit = viewModel::submitSection4,
                            onNext = viewModel::finishSection4
                        )
                        5 -> Section5View(
                            state = state.section5,
                            isBusy = state.isBusy,
                            onSetAnswer = viewModel::setSection5Answer,
                            onSubmitTeam = viewModel::submitSection5CurrentTeam,
                            onNext = viewModel::finishSection5
                        )
                        6 -> Section6View(
                            state = state.section6,
                            isBusy = state.isBusy,
                            onSetFirstTeam = viewModel::setSection6FirstTeam,
                            onSetFirstCorrect = viewModel::setSection6FirstCorrect,
                            onSetSecondCorrect = viewModel::setSection6SecondCorrect,
                            onSubmit = viewModel::submitSection6,
                            onNext = viewModel::finishSection6
                        )
                        else -> {
                            val secName = state.sections.firstOrNull { it.id == state.currentSection }?.name
                            PlaceholderSection(
                                sectionNumber = state.currentSection,
                                sectionName = secName,
                                onNext = {
                                    if (state.currentSection >= state.totalSections) {
                                        onFinishDay(state.dayId)
                                    } else {
                                        viewModel.nextSection()
                                    }
                                }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showUndoDialog) {
        ConfirmDialog(
            title = "تراجع عن آخر إجابة",
            message = "هل تريد التراجع عن آخر إجابة تم تسجيلها وعكس نقاطها؟",
            confirmText = "تراجع",
            isDestructive = true,
            onConfirm = {
                viewModel.undoLast()
                showUndoDialog = false
            },
            onDismiss = { showUndoDialog = false }
        )
    }
}
