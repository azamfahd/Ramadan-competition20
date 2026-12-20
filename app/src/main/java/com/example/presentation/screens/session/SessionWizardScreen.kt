package com.example.presentation.screens.session

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Cast
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.RamadanQuizApp
import com.example.di.appViewModel
import com.example.domain.model.Question
import com.example.presentation.common.components.ConfirmDialog
import com.example.presentation.common.components.EmptyState
import com.example.presentation.common.components.LoadingIndicator
import com.example.presentation.common.components.SectionHelpBanner
import com.example.presentation.common.components.parseHexColor
import com.example.presentation.screens.session.sections.PlaceholderSection
import com.example.presentation.screens.session.sections.Section1View
import com.example.presentation.screens.session.sections.Section2View
import com.example.presentation.screens.session.sections.Section3View
import com.example.presentation.screens.session.sections.Section4View
import com.example.presentation.screens.session.sections.Section5View
import com.example.presentation.screens.session.sections.Section6View
import com.example.presentation.screens.session.sections.Section7View
import com.example.presentation.screens.session.sections.Section8View
import com.example.presentation.screens.session.sections.Section9View
import com.example.presentation.theme.ErrorCrimson
import kotlinx.coroutines.delay

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SessionWizardScreen(
    dayId: Int,
    onBackClick: () -> Unit,
    onFinishDay: (Int) -> Unit,
    onOpenAudienceDisplay: (() -> Unit)? = null,
    onOpenLanHub: (() -> Unit)? = null,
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
            undoLastAnswer = it.useCases.undoLastAnswer,
            submitSection7 = it.useCases.submitSection7,
            submitSection8Quran = it.useCases.submitSection8Quran,
            submitSection8Transfer = it.useCases.submitSection8Transfer,
            submitSection9 = it.useCases.submitSection9,
            observeDayAssignments = it.repositories.plannerRepository::observeDayAssignments,
            getSettings = it.useCases.getSettings,
            auditRepository = it.repositories.auditRepository,
            submitSection4Round = it.useCases.submitSection4Round,
            submitSection6Custom = it.useCases.submitSection6Custom,
            teamRepository = it.repositories.teamRepository
        )
    }
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    var showUndoDialog by remember { mutableStateOf(false) }

    var timerSecondsLeft by remember(state.currentSection, state.defaultTimerSeconds) {
        mutableIntStateOf(state.defaultTimerSeconds)
    }
    var timerRunning by remember(state.currentSection) { mutableStateOf(false) }
    var showAudienceAnswer by remember(state.currentSection) { mutableStateOf(false) }

    val app = LocalContext.current.applicationContext as? RamadanQuizApp
    val audienceHolder = app?.container?.audienceDisplayHolder
    val audioPlayer = app?.container?.quizAudioPlayer
    val lanManager = app?.container?.lanSessionManager
    val lanStatusState = lanManager?.status?.collectAsStateWithLifecycle()

    LaunchedEffect(timerRunning, state.currentSection, state.soundEnabled) {
        while (timerRunning && timerSecondsLeft > 0) {
            delay(1_000L)
            timerSecondsLeft = (timerSecondsLeft - 1).coerceAtLeast(0)
            if (state.soundEnabled) {
                when (timerSecondsLeft) {
                    in 1..5 -> audioPlayer?.playCountdownTick()
                    0 -> audioPlayer?.playTimeUp()
                }
            }
            if (timerSecondsLeft == 0) {
                timerRunning = false
            }
        }
    }

    val activeQuestionForSync: Question? = when (state.currentSection) {
        1 -> if (state.section1.step != S1Step.PICK_AXIS && state.section1.hasStartedSelection) {
            state.section1.currentActiveQuestion
        } else null
        2 -> state.section2.selectedQuestion
        3 -> if (state.section3.step == S3Step.ANSWER_TEAM_B) state.section3.teamBQuestion else state.section3.teamAQuestion
        4 -> state.section4.selectedQuestion
        5 -> state.section5.statements.firstOrNull()
        6 -> state.section6.question
        7 -> state.section7.selectedQuestion
        8 -> state.section8.selectedQuestion
        9 -> state.section9.selectedQuestion
        else -> null
    }

    LaunchedEffect(state.currentSection, activeQuestionForSync?.id) {
        lanManager?.resetQuestionRound()
    }

    LaunchedEffect(state, timerSecondsLeft, timerRunning, showAudienceAnswer) {
        val holder = audienceHolder ?: return@LaunchedEffect
        val currentSec = state.currentSectionObj
        val activeQuestion = activeQuestionForSync
        val activeTeamName: String? = when (state.currentSection) {
            1 -> {
                val s1 = state.section1
                val c = s1.currentContestant
                val t = s1.currentActiveTeam
                if (s1.isIndividualMode && c != null) {
                    "${c.name}${t?.let { " (${it.name})" }.orEmpty()}"
                } else {
                    t?.name
                }
            }
            2 -> state.section2.currentContestant?.name
            3 -> if (state.section3.step == S3Step.ANSWER_TEAM_B) state.section3.teamB?.name else state.section3.teamA?.name
            4 -> state.section4.selectedTeam?.name
            5 -> if (state.section5.currentTeam == S5Team.TEAM_B) state.section5.teamB?.name else state.section5.teamA?.name
            else -> null
        }
        val awaitingCardPickPrompt = when {
            state.currentSection == 1 && state.section1.step != S1Step.PICK_AXIS && !state.section1.hasStartedSelection ->
                "بانتظار اختيار البطاقة رقم 1 أو رقم 2..."
            state.currentSection == 4 && state.section4.selectedQuestion == null && state.section4.pairQuestions.isNotEmpty() ->
                "بانتظار اختيار البطاقة رقم 1 أو رقم 2..."
            else -> null
        }
        val surahHint = activeQuestion?.surahName?.takeIf { it.isNotBlank() }?.let { surah ->
            if (!activeQuestion.ayahNumber.isNullOrBlank()) "سورة $surah • آية ${activeQuestion.ayahNumber}" else "سورة $surah"
        }
        holder.update { prev ->
            prev.copy(
                competitionName = "${state.competitionName} • ${state.hijriYear}",
                organizerName = state.organizerName,
                dayId = state.dayId,
                sectionNumber = state.currentPositionIndex + 1,
                sectionName = currentSec?.name ?: "الفقرة ${state.currentSection}",
                questionText = activeQuestion?.text ?: awaitingCardPickPrompt,
                questionType = activeQuestion?.questionType?.name ?: "DIRECT",
                options = activeQuestion?.options.orEmpty(),
                requiredLetter = activeQuestion?.requiredLetter,
                surahHint = surahHint,
                revealedAnswer = activeQuestion?.answer,
                showAnswer = showAudienceAnswer && activeQuestion != null,
                timerSecondsLeft = timerSecondsLeft,
                timerRunning = timerRunning,
                activeTeamName = activeTeamName,
                teams = state.teams
            )
        }
    }

    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            when (event) {
                is WizardEvent.Error -> snackbarHostState.showSnackbar(event.message)
                is WizardEvent.Info -> snackbarHostState.showSnackbar(event.message)
            }
        }
    }

    LaunchedEffect(app) {
        val bus = app?.container?.committeeActionBus ?: return@LaunchedEffect
        bus.collect { action ->
            when (action.type) {
                com.example.domain.model.CommitteeActionType.REVEAL_ANSWER -> {
                    showAudienceAnswer = true
                    snackbarHostState.showSnackbar("لجنة التحكيم (${action.memberName}): كشف الإجابة")
                }
                com.example.domain.model.CommitteeActionType.HIDE_ANSWER -> {
                    showAudienceAnswer = false
                    snackbarHostState.showSnackbar("لجنة التحكيم (${action.memberName}): إخفاء الإجابة")
                }
                com.example.domain.model.CommitteeActionType.TIMER_START -> {
                    timerRunning = true
                }
                com.example.domain.model.CommitteeActionType.TIMER_PAUSE -> {
                    timerRunning = false
                }
                com.example.domain.model.CommitteeActionType.TIMER_RESET -> {
                    timerRunning = false
                    timerSecondsLeft = state.defaultTimerSeconds
                }
                com.example.domain.model.CommitteeActionType.NEXT_QUESTION -> {
                    showAudienceAnswer = false
                    viewModel.nextSection()
                }
                com.example.domain.model.CommitteeActionType.PREV_QUESTION -> {
                    showAudienceAnswer = false
                    viewModel.previousSection()
                }
                com.example.domain.model.CommitteeActionType.SWITCH_TEAM -> {
                    if (action.targetTeamName.isNotBlank()) {
                        viewModel.switchActiveTeamByName(action.targetTeamName)
                    }
                }
                com.example.domain.model.CommitteeActionType.SCORE_ADJUST -> {
                    if (action.targetTeamName.isNotBlank() && action.pointsDelta != 0) {
                        viewModel.adjustTeamScoreByCommittee(
                            teamName = action.targetTeamName,
                            pointsDelta = action.pointsDelta,
                            memberName = action.memberName
                        )
                    }
                }
            }
        }
    }

    val nextAction: () -> Unit = {
        if (state.hasNextSection) viewModel.nextSection() else onFinishDay(state.dayId)
    }
    val nextLabel = state.nextSectionName ?: "إنهاء اليوم والملخص"

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "يوم ${state.dayId} — ${state.currentPositionIndex + 1}/${state.totalSections}",
                            style = MaterialTheme.typography.titleMedium
                        )
                        LinearProgressIndicator(
                            progress = { (state.currentPositionIndex + 1) / state.totalSections.coerceAtLeast(1).toFloat() },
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
                    if (onOpenLanHub != null) {
                        IconButton(
                            onClick = onOpenLanHub,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("wizard_lan_hub_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Wifi,
                                contentDescription = "البث المحلي وأجهزة الفرق"
                            )
                        }
                    }
                    if (onOpenAudienceDisplay != null) {
                        IconButton(
                            onClick = onOpenAudienceDisplay,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("wizard_audience_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Cast,
                                contentDescription = "شاشة العرض الجماهيري"
                            )
                        }
                    }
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

            // Live Timer + Audience Synchronization Controls
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Timer,
                            contentDescription = null,
                            tint = if (timerSecondsLeft in 1..5) ErrorCrimson else MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "${timerSecondsLeft}ث",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (timerSecondsLeft in 1..5) ErrorCrimson else MaterialTheme.colorScheme.onSurface
                        )
                        IconButton(
                            onClick = { timerRunning = !timerRunning },
                            modifier = Modifier.testTag("wizard_timer_toggle")
                        ) {
                            Icon(
                                imageVector = if (timerRunning) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                contentDescription = if (timerRunning) "إيقاف المؤقت" else "تشغيل المؤقت"
                            )
                        }
                        IconButton(
                            onClick = {
                                timerRunning = false
                                timerSecondsLeft = state.defaultTimerSeconds
                            },
                            modifier = Modifier.testTag("wizard_timer_reset")
                        ) {
                            Icon(Icons.Filled.Replay, contentDescription = "إعادة المؤقت")
                        }
                        TextButton(onClick = { timerSecondsLeft += 10 }) {
                            Text("+10ث")
                        }
                    }

                    FilterChip(
                        selected = showAudienceAnswer,
                        onClick = { showAudienceAnswer = !showAudienceAnswer },
                        label = { Text(if (showAudienceAnswer) "إجابة معروضة" else "إخفاء الإجابة") },
                        leadingIcon = {
                            Icon(
                                imageVector = if (showAudienceAnswer) Icons.Filled.Visibility else Icons.Filled.VisibilityOff,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    )
                }
            }

            // Ordered Sections Quick-Jump Strip
            if (state.orderedSections.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 12.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    state.orderedSections.forEachIndexed { idx, sec ->
                        FilterChip(
                            selected = sec.id == state.currentSection,
                            onClick = { viewModel.advanceToSection(sec.id) },
                            label = { Text("${idx + 1}. ${sec.name}") },
                            modifier = Modifier.testTag("wizard_section_chip_${sec.id}")
                        )
                    }
                }
            }

            val lanStatus = lanStatusState?.value
            if (lanStatus != null && lanStatus.isRunning) {
                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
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
                                    imageVector = Icons.Filled.NotificationsActive,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = lanStatus.buzzerWinner?.let { "أسرع جرس: ${it.teamName}" }
                                        ?: "الشبكة نشطة (${lanStatus.connectedClients.size} أجهزة) — الجرس جاهز",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            TextButton(
                                onClick = { lanManager.resetQuestionRound() },
                                modifier = Modifier.testTag("wizard_lan_reset_buzzer")
                            ) {
                                Text("تصفير الجرس")
                            }
                        }
                        if (lanStatus.teamSubmissions.isNotEmpty()) {
                            Text(
                                text = lanStatus.teamSubmissions.values.joinToString(" | ") {
                                    "${it.teamName}: ${it.answerText}"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }
                    }
                }
            }

            // Contextual Section Guide Banner
            state.currentSectionObj?.let { sec ->
                SectionHelpBanner(
                    section = sec,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                )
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
                                title = "لا توجد محاور للفقرة 1",
                                subtitle = "أضف محاور أو أسئلة للفقرة 1 من بنك الأسئلة، أو تخطَّ هذه الفقرة.",
                                actionText = "تخطي الفقرة",
                                onAction = nextAction
                            )
                        } else {
                            Section1View(
                                state = state.section1,
                                isBusy = state.isBusy,
                                nextSectionLabel = nextLabel,
                                onSetStartingTeam = viewModel::setStartingTeam,
                                onFlipStartingTeam = viewModel::flipStartingTeamCoin,
                                onSelectAxis = viewModel::selectAxis,
                                onSelectQuestionChoice = viewModel::selectSection1QuestionChoice,
                                onClearQuestionChoice = viewModel::clearSection1Choice,
                                onSelectPair = viewModel::selectSection1Pair,
                                onResetAxis = viewModel::resetAxisSelection,
                                onSubmitTeamDecision = viewModel::submitSection1TeamDecision,
                                onSubmitAnswer = viewModel::submitSection1Answer,
                                onNextAfterTeamA = viewModel::nextAfterTeamA,
                                onBackToTeamA = viewModel::backToTeamA,
                                onNextAfterTeamB = {
                                    if (state.hasNextSection) viewModel.nextAfterTeamB() else onFinishDay(state.dayId)
                                },
                                onFinishSection = nextAction
                            )
                        }
                        2 -> Section2View(
                            state = state.section2,
                            isBusy = state.isBusy,
                            nextSectionLabel = nextLabel,
                            onPickContestant = viewModel::pickSection2Contestant,
                            onSelectSlot = viewModel::selectSection2Slot,
                            onPickQuestion = viewModel::pickSection2Question,
                            onSubmitAnswer = viewModel::submitSection2SlotAnswer,
                            onCancel = viewModel::cancelSection2Current,
                            onFinish = nextAction
                        )
                        3 -> Section3View(
                            state = state.section3,
                            isBusy = state.isBusy,
                            nextSectionLabel = nextLabel,
                            onToggleMode = viewModel::toggleSection3Mode,
                            onSubmitContestantGuess = viewModel::submitSection3ContestantGuess,
                            onSubmit = viewModel::submitSection3Answer,
                            onNext = nextAction
                        )
                        4 -> Section4View(
                            state = state.section4,
                            isBusy = state.isBusy,
                            nextSectionLabel = nextLabel,
                            onSelectTopic = viewModel::selectSection4Topic,
                            onSelectPairCard = viewModel::selectSection4PairCard,
                            onSelectQuestion = viewModel::selectSection4Question,
                            onSelectTeam = viewModel::selectSection4Team,
                            onSkipQuestion = viewModel::skipSection4Question,
                            onSubmit = viewModel::submitSection4,
                            onNext = nextAction
                        )
                        5 -> Section5View(
                            state = state.section5,
                            isBusy = state.isBusy,
                            nextSectionLabel = nextLabel,
                            onSelectContestant = viewModel::selectSection5Contestant,
                            onSetAnswer = viewModel::setSection5Answer,
                            onSubmitTeam = viewModel::submitSection5CurrentTeam,
                            onNext = nextAction
                        )
                        6 -> Section6View(
                            state = state.section6,
                            isBusy = state.isBusy,
                            nextSectionLabel = nextLabel,
                            onSetFirstTeam = viewModel::setSection6FirstTeam,
                            onSetTeamPoints = viewModel::setSection6TeamPoints,
                            onSetFirstBonus = viewModel::setSection6FirstBonus,
                            onSubmit = viewModel::submitSection6,
                            onNext = nextAction
                        )
                        7 -> Section7View(
                            state = state.section7,
                            isBusy = state.isBusy,
                            nextSectionLabel = nextLabel,
                            onSelectQuestion = viewModel::selectSection7Question,
                            onSelectSpeedWinner = viewModel::selectSection7SpeedWinner,
                            onSubmitTeam = viewModel::submitSection7Team,
                            onNext = nextAction
                        )
                        8 -> Section8View(
                            state = state.section8,
                            isBusy = state.isBusy,
                            nextSectionLabel = nextLabel,
                            onSelectQuestion = viewModel::selectSection8Question,
                            onSubmitTeam = viewModel::submitSection8Team,
                            onTransferPoints = viewModel::submitSection8Transfer,
                            onNext = nextAction
                        )
                        9 -> Section9View(
                            state = state.section9,
                            isBusy = state.isBusy,
                            hasNextSection = state.hasNextSection,
                            nextSectionLabel = nextLabel,
                            onSelectQuestion = viewModel::selectSection9Question,
                            onSubmitTeam = viewModel::submitSection9Team,
                            onNext = nextAction,
                            onFinishDay = { onFinishDay(state.dayId) }
                        )
                        else -> {
                            val secName = state.currentSectionObj?.name
                            PlaceholderSection(
                                sectionNumber = state.currentSection,
                                sectionName = secName,
                                onNext = nextAction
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
