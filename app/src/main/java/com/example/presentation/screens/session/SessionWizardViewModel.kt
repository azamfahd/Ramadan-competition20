package com.example.presentation.screens.session

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.domain.model.AppSettings
import com.example.domain.model.Axis
import com.example.domain.model.Contestant
import com.example.domain.model.Day
import com.example.domain.model.DayStatus
import com.example.domain.model.Question
import com.example.domain.model.QuestionAssignment
import com.example.domain.model.QuestionType
import com.example.domain.model.Section
import com.example.domain.model.SectionDefaults
import com.example.domain.model.SectionParticipationMode
import com.example.domain.model.SessionAnswer
import com.example.domain.model.Team
import com.example.domain.repository.AuditRepository
import com.example.domain.repository.TeamRepository
import com.example.domain.scoring.ScoringRules
import com.example.domain.usecase.axis.GetAxesUseCase
import com.example.domain.usecase.contestant.GetContestantsUseCase
import com.example.domain.usecase.question.GetQuestionsUseCase
import com.example.domain.usecase.session.GetAnswersForDayUseCase
import com.example.domain.usecase.session.GetDayUseCase
import com.example.domain.usecase.session.GetSectionsUseCase
import com.example.domain.usecase.session.StartDayUseCase
import com.example.domain.usecase.session.SubmitSection3AnswerUseCase
import com.example.domain.usecase.session.SubmitSection4AnswerUseCase
import com.example.domain.usecase.session.SubmitSection4RoundUseCase
import com.example.domain.usecase.session.SubmitSection5BatchUseCase
import com.example.domain.usecase.session.SubmitSection6CustomResultUseCase
import com.example.domain.usecase.session.SubmitSection6ResultUseCase
import com.example.domain.usecase.session.SubmitSection7ResultUseCase
import com.example.domain.usecase.session.SubmitSection8QuranResultUseCase
import com.example.domain.usecase.session.SubmitSection8TransferUseCase
import com.example.domain.usecase.session.SubmitSection9ResultUseCase
import com.example.domain.usecase.session.SubmitSessionAnswerUseCase
import com.example.domain.usecase.session.UndoLastAnswerUseCase
import com.example.domain.usecase.session.UpdateCurrentSectionUseCase
import com.example.domain.usecase.session.UpdateSessionAxisUseCase
import com.example.domain.usecase.settings.GetSettingsUseCase
import com.example.domain.usecase.team.GetTeamsUseCase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class SessionWizardViewModel(
    private val dayId: Int,
    getDay: GetDayUseCase,
    getSections: GetSectionsUseCase,
    getTeams: GetTeamsUseCase,
    getContestants: GetContestantsUseCase,
    getAxes: GetAxesUseCase,
    getQuestions: GetQuestionsUseCase,
    getAnswersForDay: GetAnswersForDayUseCase,
    private val startDay: StartDayUseCase,
    private val updateCurrentSection: UpdateCurrentSectionUseCase,
    private val updateSessionAxis: UpdateSessionAxisUseCase,
    private val submitSessionAnswer: SubmitSessionAnswerUseCase,
    private val submitSection3: SubmitSection3AnswerUseCase,
    private val submitSection4: SubmitSection4AnswerUseCase,
    private val submitSection5: SubmitSection5BatchUseCase,
    private val submitSection6: SubmitSection6ResultUseCase,
    private val undoLastAnswer: UndoLastAnswerUseCase,
    private val submitSection7: SubmitSection7ResultUseCase? = null,
    private val submitSection8Quran: SubmitSection8QuranResultUseCase? = null,
    private val submitSection8Transfer: SubmitSection8TransferUseCase? = null,
    private val submitSection9: SubmitSection9ResultUseCase? = null,
    observeDayAssignments: ((Int) -> Flow<List<QuestionAssignment>>)? = null,
    getSettings: GetSettingsUseCase? = null,
    private val auditRepository: AuditRepository? = null,
    private val submitSection4Round: SubmitSection4RoundUseCase? = null,
    private val submitSection6Custom: SubmitSection6CustomResultUseCase? = null,
    private val teamRepository: TeamRepository? = null
) : ViewModel() {

    private data class LocalControls(
        val s1ViewingTeamB: Boolean = false,
        val s1ChoiceIndex: Int = 0, // 0 = السؤال #1 ، 1 = السؤال #2
        val s1Error: String? = null,
        val s2ContestantId: Int? = null,
        val s2SlotIndex: Int? = null,
        val s2QuestionId: Int? = null,
        val s3ForceCollective: Boolean? = null,
        val s4Topic: String = "الكل",
        val s4QuestionId: Int? = null,
        val s4TeamId: Int? = null,
        val s4TurnMessage: String? = null,
        val s5TeamAContestantId: Int? = null,
        val s5TeamBContestantId: Int? = null,
        val s5TeamAAnswers: Map<Int, Boolean> = emptyMap(),
        val s5TeamBAnswers: Map<Int, Boolean> = emptyMap(),
        val s6FirstTeamId: Int? = null,
        val s6FirstCorrect: Boolean? = null,
        val s6SecondCorrect: Boolean? = null,
        val s6FirstPoints: Int = 5,
        val s6FirstAllCorrectBonus: Boolean = true,
        val s6SecondPoints: Int = 4,
        val s6SecondAllCorrectBonus: Boolean = false,
        val s7QuestionId: Int? = null,
        val s7SpeedWinnerTeamId: Int? = null,
        val s8QuestionId: Int? = null,
        val s8TransferDone: Boolean = false,
        val s9QuestionId: Int? = null,
        val isBusy: Boolean = false
    )

    private val localControls = MutableStateFlow(LocalControls())
    private val _events = Channel<WizardEvent>(Channel.BUFFERED)
    val events = _events.receiveAsFlow()

    init {
        viewModelScope.launch {
            val day = getDay(dayId).first()
            if (day?.status == DayStatus.COMPLETED) {
                _events.send(WizardEvent.Error("هذا اليوم منتهٍ — افتح الملخص"))
            } else {
                startDay(dayId)
            }
        }
    }

    private val coreDataFlow = combine(
        getDay(dayId),
        getSections(),
        getTeams(),
        getContestants(),
        getAxes()
    ) { day, sections, teams, contestants, axes ->
        CoreSnapshot(day, sections, teams, contestants, axes)
    }

    private val extraDataFlow = combine(
        observeDayAssignments?.invoke(dayId) ?: flowOf(emptyList()),
        getSettings?.invoke() ?: flowOf(AppSettings())
    ) { assignments, settings ->
        assignments to settings
    }

    val state: StateFlow<WizardState> = combine(
        coreDataFlow,
        getQuestions(),
        getAnswersForDay(dayId),
        extraDataFlow,
        localControls
    ) { core, rawQuestions, answers, extra, controls ->
        val (assignments, settings) = extra
        val questions = rawQuestions.filter { !it.isArchived }
        val questionById = questions.associateBy { it.id }
        val day = core.day
        val teams = core.teams
        val teamA = teams.getOrNull(0)
        val teamB = teams.getOrNull(1)
        val teamAContestants = teamA?.let { t ->
            core.contestants.filter { it.teamId == t.id }.sortedBy { it.displayNumber }
        }.orEmpty()
        val teamBContestants = teamB?.let { t ->
            core.contestants.filter { it.teamId == t.id }.sortedBy { it.displayNumber }
        }.orEmpty()

        val allSections = core.sections.ifEmpty { SectionDefaults.defaultSections }
        val orderedSections = allSections
            .filter { it.isEnabled }
            .sortedBy { it.sortOrder }
            .ifEmpty { SectionDefaults.defaultSections }

        val activeSectionId = day?.currentSection?.coerceIn(1, 9)
            ?: orderedSections.firstOrNull()?.id
            ?: 1
        val currentSectionObj = allSections.firstOrNull { it.id == activeSectionId }
            ?: SectionDefaults.byId(activeSectionId)
        val currentPosIndex = orderedSections.indexOfFirst { it.id == activeSectionId }
            .let { if (it >= 0) it else 0 }
        val nextSectionObj = orderedSections.getOrNull(currentPosIndex + 1)

        fun prioritized(sectionId: Int, fallbackAll: Boolean = false): List<Question> {
            val assignedIds = assignments
                .filter { it.sectionId == sectionId }
                .sortedBy { if (it.isReserve) 1 else 0 }
                .map { it.questionId }
                .toSet()
            val secQuestions = questions.filter { it.sectionId == sectionId }
            val pool = if (secQuestions.isNotEmpty() || !fallbackAll) secQuestions else questions
            return pool.sortedWith(
                compareBy<Question> { if (it.id in assignedIds) 0 else 1 }
                    .thenBy { if (it.isUsed) 1 else 0 }
                    .thenBy { it.id }
            )
        }

        // -------- Section 1 (الجماعية ذات الخمسة محاور) --------
        val sec1Config = allSections.firstOrNull { it.id == 1 } ?: SectionDefaults.byId(1)
        val s1Individual = sec1Config.participationMode == SectionParticipationMode.INDIVIDUAL
        val s1Questions = prioritized(1)
        val axisQuestionCounts = s1Questions
            .mapNotNull { it.axisId }
            .groupingBy { it }
            .eachCount()
        val s1Answers = answers.filter { it.sectionId == 1 }
        val selectedAxisId = day?.sessionAxisId
        val axisQuestions = if (selectedAxisId != null) {
            s1Questions.filter { it.axisId == selectedAxisId }
        } else {
            emptyList()
        }
        val firstQ = axisQuestions.getOrNull(0)
        val secondQ = axisQuestions.getOrNull(1) ?: firstQ
        val teamAQ = if (controls.s1ChoiceIndex == 1) secondQ else firstQ
        val teamBQ = if (controls.s1ChoiceIndex == 1) firstQ else secondQ

        val s1AnsweredIds = s1Answers.mapNotNull { it.contestantId }.toSet()

        fun axisAnsweredByTeam(axisId: Int, teamId: Int?): Boolean {
            if (teamId == null) return false
            val axQIds = s1Questions.filter { it.axisId == axisId }.map { it.id }.toSet()
            val oralQId = -axisId
            return s1Answers.any {
                it.teamId == teamId && (it.questionId in axQIds || it.questionId == oralQId)
            }
        }

        val completedAxisIds = core.axes.filter { ax ->
            axisAnsweredByTeam(ax.id, teamA?.id) && axisAnsweredByTeam(ax.id, teamB?.id)
        }.map { it.id }.toSet()

        val teamAAnsweredCurrent = selectedAxisId?.let { axisAnsweredByTeam(it, teamA?.id) } ?: false
        val teamBAnsweredCurrent = selectedAxisId?.let { axisAnsweredByTeam(it, teamB?.id) } ?: false
        val teamBHasAnyIndividual = teamBContestants.any { it.id in s1AnsweredIds }
        val teamAAllIndividual = teamAContestants.isNotEmpty() &&
            teamAContestants.all { it.id in s1AnsweredIds }

        val s1Step = when {
            selectedAxisId == null -> S1Step.PICK_AXIS
            s1Individual && axisQuestions.size >= 2 -> {
                if (controls.s1ViewingTeamB || teamBHasAnyIndividual || teamAAllIndividual) {
                    if (controls.s1ViewingTeamB || teamBHasAnyIndividual) S1Step.ANSWER_TEAM_B else S1Step.ANSWER_TEAM_A
                } else {
                    S1Step.ANSWER_TEAM_A
                }
            }
            controls.s1ViewingTeamB || teamBAnsweredCurrent -> S1Step.ANSWER_TEAM_B
            else -> S1Step.ANSWER_TEAM_A
        }

        val section1State = Section1State(
            sectionConfig = sec1Config,
            axes = core.axes,
            selectedAxisId = selectedAxisId,
            axisQuestionCounts = axisQuestionCounts,
            teamAQuestion = teamAQ,
            teamBQuestion = teamBQ,
            selectedChoiceIndex = controls.s1ChoiceIndex,
            teamA = teamA,
            teamB = teamB,
            teamAContestants = teamAContestants,
            teamBContestants = teamBContestants,
            answeredContestantIds = s1AnsweredIds,
            teamAAnsweredCurrentAxis = teamAAnsweredCurrent,
            teamBAnsweredCurrentAxis = teamBAnsweredCurrent,
            completedAxisIds = completedAxisIds,
            isIndividualMode = s1Individual,
            step = s1Step,
            error = controls.s1Error
        )

        // -------- Section 2 (الفردية — 4 أسئلة × حتى 14 متسابقاً) --------
        val sec2Config = allSections.firstOrNull { it.id == 2 } ?: SectionDefaults.byId(2)
        val allContestantsSorted = (teamAContestants + teamBContestants)
            .ifEmpty { core.contestants.sortedBy { it.displayNumber } }
        val s2Answers = answers.filter { it.sectionId == 2 }
        val slotAnswersByContestant = buildSection2SlotMap(s2Answers, questionById)
        val s2AnsweredIds = slotAnswersByContestant.keys
        val s2CompletedIds = slotAnswersByContestant
            .filterValues { it.size >= ScoringRules.S2_QUESTIONS_PER_CONTESTANT }
            .keys
        val s2Remaining = allContestantsSorted.filter { it.id !in s2CompletedIds }
        val currentS2Contestant = controls.s2ContestantId?.let { cid ->
            allContestantsSorted.firstOrNull { it.id == cid }
        }
        val currentSlotsMap = currentS2Contestant?.let { slotAnswersByContestant[it.id] }.orEmpty()
        val inferredNextSlot = (0..3).firstOrNull { it !in currentSlotsMap } ?: 0
        val activeSlotIndex = (controls.s2SlotIndex ?: inferredNextSlot).coerceIn(0, 3)

        val s2AssignedIds = assignments.filter { it.sectionId == 2 }.map { it.questionId }.toSet()
        val orderedS2Questions = questions.sortedWith(
            compareBy<Question> { if (it.id in s2AssignedIds) 0 else 1 }
                .thenBy { if (it.sectionId == 2) 0 else 1 }
                .thenBy { if (it.isUsed) 1 else 0 }
                .thenBy { it.sectionId }
                .thenBy { it.id }
        )
        val selectedS2Question = controls.s2QuestionId?.let { qid ->
            orderedS2Questions.firstOrNull { it.id == qid }
        }
        val s2Step = when {
            currentS2Contestant != null -> S2Step.PICK_QUESTION
            s2Remaining.isEmpty() && allContestantsSorted.isNotEmpty() -> S2Step.DONE
            else -> S2Step.PICK_CONTESTANT
        }
        val s2TeamAPts = teamA?.let { t -> s2Answers.filter { it.teamId == t.id }.sumOf { it.pointsAwarded } } ?: 0
        val s2TeamBPts = teamB?.let { t -> s2Answers.filter { it.teamId == t.id }.sumOf { it.pointsAwarded } } ?: 0
        val section2State = Section2State(
            sectionConfig = sec2Config,
            allContestants = allContestantsSorted,
            remaining = s2Remaining,
            answeredIds = s2AnsweredIds,
            completedContestantIds = s2CompletedIds,
            slotAnswersByContestant = slotAnswersByContestant,
            activeSlotIndex = activeSlotIndex,
            currentContestant = currentS2Contestant,
            availableQuestions = orderedS2Questions,
            selectedQuestion = selectedS2Question,
            teamAPointsInSec2 = s2TeamAPts,
            teamBPointsInSec2 = s2TeamBPts,
            step = s2Step
        )

        // -------- Section 3 (فقرة التخمين) --------
        val sec3Config = allSections.firstOrNull { it.id == 3 } ?: SectionDefaults.byId(3)
        val q3 = prioritized(3, fallbackAll = true)
        val s3Answers = answers.filter { it.sectionId == 3 }
        val useCollectiveS3 = controls.s3ForceCollective
            ?: (sec3Config.participationMode == SectionParticipationMode.COLLECTIVE)
        val s3AnsweredContestantIds = s3Answers.mapNotNull { it.contestantId }.toSet()
        val s3TeamAAnswered = if (useCollectiveS3) {
            teamA != null && s3Answers.any { it.teamId == teamA.id }
        } else {
            teamAContestants.isNotEmpty() && teamAContestants.all { it.id in s3AnsweredContestantIds }
        }
        val s3TeamBAnswered = if (useCollectiveS3) {
            teamB != null && s3Answers.any { it.teamId == teamB.id }
        } else {
            teamBContestants.isNotEmpty() && teamBContestants.all { it.id in s3AnsweredContestantIds }
        }
        val s3Step = when {
            !s3TeamAAnswered -> S3Step.ANSWER_TEAM_A
            !s3TeamBAnswered -> S3Step.ANSWER_TEAM_B
            else -> S3Step.DONE
        }
        val section3State = Section3State(
            sectionConfig = sec3Config,
            teamAQuestion = q3.getOrNull(0),
            teamBQuestion = q3.getOrNull(1) ?: q3.getOrNull(0),
            teamAAnswered = s3TeamAAnswered,
            teamBAnswered = s3TeamBAnswered,
            step = s3Step,
            teamA = teamA,
            teamB = teamB,
            teamAContestants = teamAContestants,
            teamBContestants = teamBContestants,
            answeredContestantIds = s3AnsweredContestantIds,
            useCollectiveMode = useCollectiveS3
        )

        // -------- Section 4 (جماعية المحاور وتبادل الدور) --------
        val sec4Config = allSections.firstOrNull { it.id == 4 } ?: SectionDefaults.byId(4)
        val q4 = prioritized(4, fallbackAll = true)
        val s4Answers = answers.filter { it.sectionId == 4 }
        val activeS4Team = (controls.s4TeamId?.let { tid -> teams.firstOrNull { it.id == tid } }) ?: teamA
        val section4State = Section4State(
            sectionConfig = sec4Config,
            questions = q4,
            selectedTopic = controls.s4Topic,
            selectedQuestion = controls.s4QuestionId?.let { qid -> q4.firstOrNull { it.id == qid } }
                ?: q4.firstOrNull(),
            selectedTeam = activeS4Team,
            teams = teams,
            roundsCount = s4Answers.size,
            lastTurnMessage = controls.s4TurnMessage,
            isSubmitted = false
        )

        // -------- Section 5 (صح أم خطأ — 5 أسئلة يومياً) --------
        val sec5Config = allSections.firstOrNull { it.id == 5 } ?: SectionDefaults.byId(5)
        val q5 = prioritized(5)
            .ifEmpty { questions.filter { it.questionType == QuestionType.TRUE_FALSE } }
            .ifEmpty { questions.sortedBy { it.id } }
            .take(ScoringRules.S5_DAILY_TARGET)
        val s5Answers = answers.filter { it.sectionId == 5 }
        val s5SavedTeamA = teamA?.let { t ->
            s5Answers.filter { it.teamId == t.id }.associate { it.questionId to it.isCorrect }
        }.orEmpty()
        val s5SavedTeamB = teamB?.let { t ->
            s5Answers.filter { it.teamId == t.id }.associate { it.questionId to it.isCorrect }
        }.orEmpty()
        val s5TeamADone = teamA != null && q5.isNotEmpty() && q5.all { it.id in s5SavedTeamA }
        val s5TeamBDone = teamB != null && q5.isNotEmpty() && q5.all { it.id in s5SavedTeamB }
        val s5CurrentTeam = when {
            !s5TeamADone -> S5Team.TEAM_A
            !s5TeamBDone -> S5Team.TEAM_B
            else -> S5Team.DONE
        }
        val section5State = Section5State(
            sectionConfig = sec5Config,
            statements = q5,
            teamA = teamA,
            teamB = teamB,
            teamAContestants = teamAContestants,
            teamBContestants = teamBContestants,
            selectedTeamAContestantId = controls.s5TeamAContestantId ?: teamAContestants.firstOrNull()?.id,
            selectedTeamBContestantId = controls.s5TeamBContestantId ?: teamBContestants.firstOrNull()?.id,
            teamAAnswers = s5SavedTeamA + controls.s5TeamAAnswers,
            teamBAnswers = s5SavedTeamB + controls.s5TeamBAnswers,
            currentTeam = s5CurrentTeam
        )

        // -------- Section 6 (الترتيب — 10 عناصر مخربطة) --------
        val sec6Config = allSections.firstOrNull { it.id == 6 } ?: SectionDefaults.byId(6)
        val q6 = prioritized(6, fallbackAll = true)
        val s6Submitted = answers.count { it.sectionId == 6 } >= 2
        val section6State = Section6State(
            sectionConfig = sec6Config,
            question = q6.firstOrNull(),
            teamA = teamA,
            teamB = teamB,
            firstTeam = (controls.s6FirstTeamId?.let { tid -> teams.firstOrNull { it.id == tid } }) ?: teamA,
            firstCorrect = controls.s6FirstCorrect,
            secondCorrect = controls.s6SecondCorrect,
            firstTeamPoints = controls.s6FirstPoints,
            firstTeamAllCorrectBonus = controls.s6FirstAllCorrectBonus,
            secondTeamPoints = controls.s6SecondPoints,
            secondTeamAllCorrectBonus = controls.s6SecondAllCorrectBonus,
            isSubmitted = s6Submitted
        )

        // -------- Section 7 (السؤال المشترك) --------
        val sec7Config = allSections.firstOrNull { it.id == 7 } ?: SectionDefaults.byId(7)
        val q7 = prioritized(7, fallbackAll = true)
        val s7Answers = answers.filter { it.sectionId == 7 }
        val section7State = Section7State(
            sectionConfig = sec7Config,
            questions = q7,
            selectedQuestion = controls.s7QuestionId?.let { qid -> q7.firstOrNull { it.id == qid } } ?: q7.firstOrNull(),
            teamA = teamA,
            teamB = teamB,
            teamAEvaluated = teamA != null && s7Answers.any { it.teamId == teamA.id },
            teamBEvaluated = teamB != null && s7Answers.any { it.teamId == teamB.id },
            speedWinnerTeamId = controls.s7SpeedWinnerTeamId
        )

        // -------- Section 8 (السؤال الجماعي القرآني) --------
        val sec8Config = allSections.firstOrNull { it.id == 8 } ?: SectionDefaults.byId(8)
        val q8 = prioritized(8, fallbackAll = true)
        val s8Answers = answers.filter { it.sectionId == 8 }
        val section8State = Section8State(
            sectionConfig = sec8Config,
            questions = q8,
            selectedQuestion = controls.s8QuestionId?.let { qid -> q8.firstOrNull { it.id == qid } } ?: q8.firstOrNull(),
            teamA = teamA,
            teamB = teamB,
            teamAEvaluated = teamA != null && s8Answers.any { it.teamId == teamA.id },
            teamBEvaluated = teamB != null && s8Answers.any { it.teamId == teamB.id },
            transferDone = controls.s8TransferDone
        )

        // -------- Section 9 (السؤال الختامي المفتوح) --------
        val sec9Config = allSections.firstOrNull { it.id == 9 } ?: SectionDefaults.byId(9)
        val q9 = prioritized(9, fallbackAll = true)
        val s9Answers = answers.filter { it.sectionId == 9 }
        val section9State = Section9State(
            sectionConfig = sec9Config,
            questions = q9,
            selectedQuestion = controls.s9QuestionId?.let { qid -> q9.firstOrNull { it.id == qid } } ?: q9.firstOrNull(),
            teamA = teamA,
            teamB = teamB,
            teamAEvaluated = teamA != null && s9Answers.any { it.teamId == teamA.id },
            teamBEvaluated = teamB != null && s9Answers.any { it.teamId == teamB.id }
        )

        WizardState(
            dayId = dayId,
            currentSection = activeSectionId,
            currentSectionObj = currentSectionObj,
            currentPositionIndex = currentPosIndex,
            orderedSections = orderedSections,
            hasNextSection = nextSectionObj != null,
            nextSectionName = nextSectionObj?.name,
            day = day,
            sections = allSections,
            teams = teams,
            section1 = section1State,
            section2 = section2State,
            section3 = section3State,
            section4 = section4State,
            section5 = section5State,
            section6 = section6State,
            section7 = section7State,
            section8 = section8State,
            section9 = section9State,
            hasAnswersToUndo = answers.isNotEmpty(),
            isLoading = day == null,
            isBusy = controls.isBusy,
            totalSections = orderedSections.size.coerceAtLeast(1),
            defaultTimerSeconds = settings.defaultTimerSeconds.coerceIn(5, 300),
            soundEnabled = settings.soundEnabled,
            competitionName = settings.competitionName,
            organizerName = settings.organizerName,
            hijriYear = settings.hijriYear
        )
    }.flowOn(Dispatchers.Default).stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = WizardState(dayId = dayId)
    )

    private fun buildSection2SlotMap(
        s2Answers: List<SessionAnswer>,
        questionById: Map<Int, Question>
    ): Map<Int, Map<Int, Boolean>> {
        val result = mutableMapOf<Int, MutableMap<Int, Boolean>>()
        s2Answers.forEach { ans ->
            val cid = ans.contestantId ?: return@forEach
            val map = result.getOrPut(cid) { mutableMapOf() }
            val explicitSlot = if (ans.questionId in -4..-1) (-ans.questionId) - 1 else null
            val q = questionById[ans.questionId]
            val preferredSlot = explicitSlot ?: when {
                q?.questionType == QuestionType.LETTER || q?.category?.contains("حرف") == true -> 0
                q?.questionType == QuestionType.MCQ || q?.category?.contains("اختيار") == true -> 1
                q?.category?.contains("مثل") == true || q?.category?.contains("أمثال") == true -> 2
                q?.questionType == QuestionType.QURAN || q?.category?.contains("قرآن") == true -> 3
                else -> null
            }
            val finalSlot = if (preferredSlot != null && preferredSlot !in map) {
                preferredSlot
            } else {
                (0..3).firstOrNull { it !in map } ?: (map.size % 4)
            }
            map[finalSlot] = ans.isCorrect
        }
        return result
    }

    // ============ Section 1 ============
    fun selectAxis(axisId: Int) {
        viewModelScope.launch {
            localControls.update { it.copy(isBusy = true, s1Error = null, s1ViewingTeamB = false, s1ChoiceIndex = 0) }
            updateSessionAxis(dayId, axisId)
                .onFailure { e -> _events.send(WizardEvent.Error(e.message ?: "تعذر حفظ المحور")) }
            localControls.update { it.copy(isBusy = false) }
        }
    }

    fun selectSection1QuestionChoice(choiceIndex: Int) {
        localControls.update { it.copy(s1ChoiceIndex = choiceIndex.coerceIn(0, 1)) }
    }

    fun resetAxisSelection() {
        viewModelScope.launch {
            localControls.update { it.copy(s1ViewingTeamB = false, s1Error = null, s1ChoiceIndex = 0) }
            updateSessionAxis(dayId, null)
        }
    }

    fun submitSection1TeamDecision(teamId: Int, questionId: Int?, isCorrect: Boolean) {
        val s1 = state.value.section1
        val axisId = s1.selectedAxisId ?: return
        val cfg = s1.sectionConfig ?: SectionDefaults.byId(1)
        val axisName = s1.axes.firstOrNull { it.id == axisId }?.name ?: "محور $axisId"
        val effectiveQId = questionId ?: -axisId

        viewModelScope.launch {
            localControls.update { it.copy(isBusy = true) }
            submitSessionAnswer(
                dayId = dayId,
                sectionId = 1,
                questionId = effectiveQId,
                contestantId = null,
                teamId = teamId,
                isCorrect = isCorrect,
                pointsOverride = cfg.correctPoints,
                penaltyOverride = cfg.wrongPenalty,
                customReason = "الفقرة 1 ($axisName)"
            ).onFailure { e ->
                _events.send(WizardEvent.Error(e.message ?: "فشل تسجيل النتيجة"))
            }
            localControls.update { it.copy(isBusy = false) }
        }
    }

    fun submitSection1Answer(
        contestant: Contestant,
        teamId: Int,
        questionId: Int,
        isCorrect: Boolean
    ) {
        val cfg = state.value.section1.sectionConfig ?: SectionDefaults.byId(1)
        viewModelScope.launch {
            localControls.update { it.copy(isBusy = true) }
            submitSessionAnswer(
                dayId = dayId,
                sectionId = 1,
                questionId = questionId,
                contestantId = contestant.id,
                teamId = teamId,
                isCorrect = isCorrect,
                pointsOverride = cfg.correctPoints,
                penaltyOverride = cfg.wrongPenalty
            ).onFailure { e ->
                _events.send(WizardEvent.Error(e.message ?: "فشل تسجيل الإجابة"))
            }
            localControls.update { it.copy(isBusy = false) }
        }
    }

    fun nextAfterTeamA() {
        val s1 = state.value.section1
        if (s1.isIndividualMode && !s1.teamAContestants.all { it.id in s1.answeredContestantIds }) {
            _events.trySend(WizardEvent.Error("يجب تسجيل إجابة كل متسابق في الفريق الأول"))
            return
        }
        localControls.update { it.copy(s1ViewingTeamB = true) }
    }

    fun backToTeamA() {
        localControls.update { it.copy(s1ViewingTeamB = false) }
    }

    fun nextAfterTeamB() {
        val s1 = state.value.section1
        if (s1.isIndividualMode && !s1.teamBContestants.all { it.id in s1.answeredContestantIds }) {
            _events.trySend(WizardEvent.Error("يجب تسجيل إجابة كل متسابق في الفريق الثاني"))
            return
        }
        finishSection1()
    }

    fun finishSection1() = nextSection()

    // ============ Section 2 ============
    fun pickSection2Contestant(contestant: Contestant) {
        val existingSlots = state.value.section2.slotAnswersByContestant[contestant.id].orEmpty()
        val firstOpen = (0..3).firstOrNull { it !in existingSlots } ?: 0
        localControls.update {
            it.copy(s2ContestantId = contestant.id, s2SlotIndex = firstOpen, s2QuestionId = null)
        }
    }

    fun selectSection2Slot(slotIndex: Int) {
        localControls.update { it.copy(s2SlotIndex = slotIndex.coerceIn(0, 3), s2QuestionId = null) }
    }

    fun pickSection2Question(question: Question) {
        localControls.update { it.copy(s2QuestionId = question.id) }
    }

    fun submitSection2Answer(isCorrect: Boolean) = submitSection2SlotAnswer(isCorrect, oralFallback = false)

    fun submitSection2SlotAnswer(isCorrect: Boolean, oralFallback: Boolean = false) {
        val s2 = state.value.section2
        val contestant = s2.currentContestant ?: return
        val activeSlot = s2.activeSlotIndex.coerceIn(0, 3)
        val slotSpec = SectionDefaults.section2Slots[activeSlot]
        val cfg = s2.sectionConfig ?: SectionDefaults.byId(2)
        val question = s2.selectedQuestion

        if (!oralFallback && question == null) {
            _events.trySend(WizardEvent.Error("اختر سؤالاً أو استخدم التقييم الشفهي المباشر"))
            return
        }

        val effectiveQId = if (oralFallback || question == null) -(activeSlot + 1) else question.id
        val wrongPen = if (activeSlot == 0) ScoringRules.S2_LETTER_WRONG_PENALTY else cfg.wrongPenalty

        viewModelScope.launch {
            localControls.update { it.copy(isBusy = true) }
            submitSessionAnswer(
                dayId = dayId,
                sectionId = 2,
                questionId = effectiveQId,
                contestantId = contestant.id,
                teamId = contestant.teamId,
                isCorrect = isCorrect,
                pointsOverride = cfg.correctPoints,
                penaltyOverride = wrongPen,
                customReason = "الفقرة 2 (${slotSpec.shortTitleAr})"
            ).onSuccess {
                val updatedMap = s2.slotAnswersByContestant[contestant.id].orEmpty() + (activeSlot to isCorrect)
                val nextOpenSlot = (0..3).firstOrNull { it !in updatedMap }
                localControls.update {
                    if (nextOpenSlot != null) {
                        it.copy(isBusy = false, s2SlotIndex = nextOpenSlot, s2QuestionId = null)
                    } else {
                        it.copy(isBusy = false, s2ContestantId = null, s2SlotIndex = null, s2QuestionId = null)
                    }
                }
            }.onFailure { e ->
                localControls.update { it.copy(isBusy = false) }
                _events.send(WizardEvent.Error(e.message ?: "فشل تسجيل الإجابة"))
            }
        }
    }

    fun cancelSection2Current() {
        localControls.update { it.copy(s2ContestantId = null, s2SlotIndex = null, s2QuestionId = null) }
    }

    fun finishSection2() = nextSection()

    // ============ Section 3 ============
    fun toggleSection3Mode() {
        val current = state.value.section3.useCollectiveMode
        localControls.update { it.copy(s3ForceCollective = !current) }
    }

    fun submitSection3ContestantGuess(contestant: Contestant, questionId: Int, isCorrect: Boolean) {
        val cfg = state.value.section3.sectionConfig ?: SectionDefaults.byId(3)
        val correctPts = cfg.correctPoints.coerceAtLeast(1)
        val wrongPen = if (cfg.wrongPenalty <= 0) cfg.wrongPenalty else -cfg.wrongPenalty
        viewModelScope.launch {
            localControls.update { it.copy(isBusy = true) }
            submitSessionAnswer(
                dayId = dayId,
                sectionId = 3,
                questionId = questionId,
                contestantId = contestant.id,
                teamId = contestant.teamId,
                isCorrect = isCorrect,
                pointsOverride = correctPts,
                penaltyOverride = wrongPen,
                customReason = "فقرة التخمين (فردي)"
            ).onFailure { e ->
                _events.send(WizardEvent.Error(e.message ?: "فشل تسجيل التخمين"))
            }
            localControls.update { it.copy(isBusy = false) }
        }
    }

    fun submitSection3Answer(teamId: Int, otherTeamId: Int, questionId: Int, isCorrect: Boolean) {
        viewModelScope.launch {
            localControls.update { it.copy(isBusy = true) }
            submitSection3(dayId, questionId, teamId, otherTeamId, isCorrect)
                .onFailure { e ->
                    _events.send(WizardEvent.Error(e.message ?: "فشل تسجيل الإجابة"))
                }
            localControls.update { it.copy(isBusy = false) }
        }
    }

    fun finishSection3() = nextSection()

    // ============ Section 4 ============
    fun selectSection4Topic(topic: String) {
        localControls.update { it.copy(s4Topic = topic, s4QuestionId = null) }
    }

    fun selectSection4Question(question: Question) {
        localControls.update { it.copy(s4QuestionId = question.id, s4TurnMessage = null) }
    }

    fun selectSection4Team(team: Team) {
        localControls.update { it.copy(s4TeamId = team.id) }
    }

    fun submitSection4(isCorrect: Boolean) {
        val s4 = state.value.section4
        val question = s4.selectedQuestion ?: return
        val team = s4.selectedTeam ?: return
        val otherTeam = s4.teams.firstOrNull { it.id != team.id }
        val cfg = s4.sectionConfig ?: SectionDefaults.byId(4)

        viewModelScope.launch {
            localControls.update { it.copy(isBusy = true) }
            val result = if (submitSection4Round != null) {
                submitSection4Round.invoke(
                    dayId = dayId,
                    questionId = question.id,
                    teamId = team.id,
                    isCorrect = isCorrect,
                    correctPoints = cfg.correctPoints.coerceAtLeast(1),
                    wrongPenalty = cfg.wrongPenalty
                )
            } else {
                submitSection4(dayId, question.id, team.id, isCorrect)
            }
            result.onSuccess {
                if (isCorrect) {
                    val msg = "✓ أجاب ${team.name} (+${cfg.correctPoints.coerceAtLeast(1)})"
                    localControls.update {
                        it.copy(
                            isBusy = false,
                            s4QuestionId = null,
                            s4TurnMessage = msg
                        )
                    }
                } else {
                    val nextTeamId = otherTeam?.id ?: team.id
                    val msg = if (otherTeam != null) {
                        "✗ أخطأ ${team.name} (${cfg.wrongPenalty}) وتحوّل الدور إلى ${otherTeam.name}"
                    } else {
                        "✗ أخطأ ${team.name} (${cfg.wrongPenalty})"
                    }
                    localControls.update {
                        it.copy(
                            isBusy = false,
                            s4TeamId = nextTeamId,
                            s4TurnMessage = msg
                        )
                    }
                    _events.send(WizardEvent.Info(msg))
                }
            }.onFailure { e ->
                localControls.update { it.copy(isBusy = false) }
                _events.send(WizardEvent.Error(e.message ?: "فشل تسجيل الإجابة"))
            }
        }
    }

    fun finishSection4() = nextSection()

    // ============ Section 5 ============
    fun selectSection5Contestant(isTeamA: Boolean, contestantId: Int?) {
        localControls.update {
            if (isTeamA) it.copy(s5TeamAContestantId = contestantId)
            else it.copy(s5TeamBContestantId = contestantId)
        }
    }

    fun setSection5Answer(questionId: Int, isCorrect: Boolean) {
        val currentTeam = state.value.section5.currentTeam
        localControls.update {
            if (currentTeam == S5Team.TEAM_A) {
                it.copy(s5TeamAAnswers = it.s5TeamAAnswers + (questionId to isCorrect))
            } else {
                it.copy(s5TeamBAnswers = it.s5TeamBAnswers + (questionId to isCorrect))
            }
        }
    }

    fun submitSection5CurrentTeam() {
        val s5 = state.value.section5
        val isA = s5.currentTeam == S5Team.TEAM_A
        val team = if (isA) s5.teamA else s5.teamB
        val contestantId = if (isA) s5.selectedTeamAContestantId else s5.selectedTeamBContestantId
        val answers = if (isA) s5.teamAAnswers else s5.teamBAnswers
        if (team == null || answers.isEmpty()) return

        viewModelScope.launch {
            localControls.update { it.copy(isBusy = true) }
            submitSection5(dayId, team.id, answers, contestantId)
                .onFailure { e ->
                    _events.send(WizardEvent.Error(e.message ?: "فشل حفظ الإجابات"))
                }
            localControls.update { it.copy(isBusy = false) }
        }
    }

    fun finishSection5() = nextSection()

    // ============ Section 6 ============
    fun setSection6FirstTeam(team: Team) {
        localControls.update { it.copy(s6FirstTeamId = team.id) }
    }

    fun setSection6FirstCorrect(correct: Boolean) {
        localControls.update {
            it.copy(
                s6FirstCorrect = correct,
                s6FirstPoints = if (correct) 5 else 0,
                s6FirstAllCorrectBonus = correct
            )
        }
    }

    fun setSection6SecondCorrect(correct: Boolean) {
        localControls.update {
            it.copy(
                s6SecondCorrect = correct,
                s6SecondPoints = if (correct) 5 else 0,
                s6SecondAllCorrectBonus = false
            )
        }
    }

    fun setSection6TeamPoints(isFirst: Boolean, points: Int) {
        val clamped = points.coerceIn(0, 5)
        localControls.update {
            if (isFirst) {
                it.copy(
                    s6FirstPoints = clamped,
                    s6FirstAllCorrectBonus = if (clamped < 5) false else it.s6FirstAllCorrectBonus
                )
            } else {
                it.copy(s6SecondPoints = clamped, s6SecondAllCorrectBonus = false)
            }
        }
    }

    fun setSection6FirstBonus(enabled: Boolean) {
        localControls.update { it.copy(s6FirstAllCorrectBonus = enabled) }
    }

    fun submitSection6() {
        val s6 = state.value.section6
        val first = s6.firstTeam ?: return
        val second = (if (s6.teamA?.id == first.id) s6.teamB else s6.teamA) ?: return
        val firstCorrect = s6.firstCorrect ?: (s6.firstTeamPoints > 0)
        val secondCorrect = s6.secondCorrect ?: (s6.secondTeamPoints > 0)
        val qId = s6.question?.id ?: 0

        viewModelScope.launch {
            localControls.update { it.copy(isBusy = true) }
            val result = if (submitSection6Custom != null) {
                submitSection6Custom.invoke(
                    dayId = dayId,
                    questionId = qId,
                    firstTeamId = first.id,
                    firstPoints = s6.firstTeamPoints,
                    firstAllCorrectBonus = s6.firstTeamAllCorrectBonus,
                    secondTeamId = second.id,
                    secondPoints = s6.secondTeamPoints,
                    secondAllCorrectBonus = false
                )
            } else {
                submitSection6(dayId, qId, first.id, firstCorrect, second.id, secondCorrect)
            }
            result.onSuccess {
                localControls.update {
                    it.copy(
                        isBusy = false,
                        s6FirstTeamId = null,
                        s6FirstCorrect = null,
                        s6SecondCorrect = null
                    )
                }
            }.onFailure { e ->
                localControls.update { it.copy(isBusy = false) }
                _events.send(WizardEvent.Error(e.message ?: "فشل تسجيل النتيجة"))
            }
        }
    }

    fun finishSection6() = nextSection()

    // ============ Section 7 (Shared + Speed) ============
    fun selectSection7Question(question: Question) {
        localControls.update { it.copy(s7QuestionId = question.id) }
    }

    fun selectSection7SpeedWinner(teamId: Int?) {
        localControls.update { it.copy(s7SpeedWinnerTeamId = teamId) }
    }

    fun submitSection7Team(teamId: Int, isCorrect: Boolean, pointsAwarded: Int) {
        val question = state.value.section7.selectedQuestion ?: state.value.section7.questions.firstOrNull()
        val useCase = submitSection7 ?: return
        val qId = question?.id ?: 0
        viewModelScope.launch {
            localControls.update { it.copy(isBusy = true) }
            val reason = if (state.value.section7.speedWinnerTeamId == teamId && isCorrect) {
                "الفقرة 7: مشترك + أفضلية السرعة"
            } else {
                "الفقرة 7: السؤال المشترك"
            }
            useCase(dayId, qId, teamId, isCorrect, pointsAwarded, reason)
                .onSuccess {
                    auditRepository?.log(
                        operation = "SECTION_7_SUBMIT",
                        entityType = "day",
                        entityId = dayId.toString(),
                        details = "تقييم فريق $teamId في الفقرة 7 ($pointsAwarded نقطة)"
                    )
                }
                .onFailure { e -> _events.send(WizardEvent.Error(e.message ?: "تعذر حفظ تقييم الفقرة 7")) }
            localControls.update { it.copy(isBusy = false) }
        }
    }

    fun finishSection7() = nextSection()

    // ============ Section 8 (Quranic Collective + Optional Transfer) ============
    fun selectSection8Question(question: Question) {
        localControls.update { it.copy(s8QuestionId = question.id) }
    }

    fun submitSection8Team(teamId: Int, isCorrect: Boolean, pointsAwarded: Int) {
        val question = state.value.section8.selectedQuestion ?: state.value.section8.questions.firstOrNull()
        val useCase = submitSection8Quran ?: return
        val qId = question?.id ?: 0
        viewModelScope.launch {
            localControls.update { it.copy(isBusy = true) }
            useCase(dayId, qId, teamId, isCorrect, pointsAwarded)
                .onSuccess {
                    auditRepository?.log(
                        operation = "SECTION_8_QURAN_SUBMIT",
                        entityType = "day",
                        entityId = dayId.toString(),
                        details = "تقييم فريق $teamId في الفقرة القرآنية ($pointsAwarded نقطة)"
                    )
                }
                .onFailure { e -> _events.send(WizardEvent.Error(e.message ?: "تعذر حفظ تقييم الفقرة القرآنية")) }
            localControls.update { it.copy(isBusy = false) }
        }
    }

    fun submitSection8Transfer(fromTeamId: Int, toTeamId: Int, points: Int, reason: String) {
        val useCase = submitSection8Transfer ?: return
        viewModelScope.launch {
            localControls.update { it.copy(isBusy = true) }
            useCase(dayId, fromTeamId, toTeamId, points, reason.ifBlank { "تحويل نقاط الفقرة 8" })
                .onSuccess {
                    localControls.update { it.copy(s8TransferDone = true) }
                    auditRepository?.log(
                        operation = "SECTION_8_TRANSFER",
                        entityType = "day",
                        entityId = dayId.toString(),
                        details = "تحويل $points نقطة من $fromTeamId إلى $toTeamId"
                    )
                    _events.send(WizardEvent.Info("تم تحويل $points نقطة بنجاح"))
                }
                .onFailure { e -> _events.send(WizardEvent.Error(e.message ?: "تعذر تحويل النقاط")) }
            localControls.update { it.copy(isBusy = false) }
        }
    }

    fun finishSection8() = nextSection()

    // ============ Section 9 (Final Open) ============
    fun selectSection9Question(question: Question) {
        localControls.update { it.copy(s9QuestionId = question.id) }
    }

    fun submitSection9Team(teamId: Int, isCorrect: Boolean, pointsAwarded: Int, notes: String) {
        val question = state.value.section9.selectedQuestion ?: state.value.section9.questions.firstOrNull()
        val useCase = submitSection9 ?: return
        val qId = question?.id ?: 0
        viewModelScope.launch {
            localControls.update { it.copy(isBusy = true) }
            val reason = if (notes.isBlank()) "الفقرة 9 الختامية" else "الفقرة 9: $notes"
            useCase(dayId, qId, teamId, isCorrect, pointsAwarded, reason)
                .onSuccess {
                    auditRepository?.log(
                        operation = "SECTION_9_SUBMIT",
                        entityType = "day",
                        entityId = dayId.toString(),
                        details = "تقييم فريق $teamId في الفقرة الختامية ($pointsAwarded نقطة)"
                    )
                }
                .onFailure { e -> _events.send(WizardEvent.Error(e.message ?: "تعذر حفظ التقييم الختامي")) }
            localControls.update { it.copy(isBusy = false) }
        }
    }

    // ============ Undo ============
    fun undoLast() {
        viewModelScope.launch {
            localControls.update { it.copy(isBusy = true) }
            undoLastAnswer(dayId)
                .onSuccess { undoneSectionId ->
                    val s1 = state.value.section1
                    if (undoneSectionId == 1) {
                        val teamBHasAny = s1.teamBContestants.any { it.id in s1.answeredContestantIds }
                        if (!teamBHasAny) {
                            localControls.update { it.copy(s1ViewingTeamB = false) }
                        }
                    }
                    if (undoneSectionId == 5) {
                        localControls.update {
                            it.copy(s5TeamAAnswers = emptyMap(), s5TeamBAnswers = emptyMap())
                        }
                    }
                    if (undoneSectionId != state.value.currentSection) {
                        updateCurrentSection(dayId, undoneSectionId)
                    }
                    auditRepository?.log(
                        operation = "UNDO_ANSWER",
                        entityType = "day",
                        entityId = dayId.toString(),
                        details = "التراجع عن آخر إجابة في الفقرة $undoneSectionId"
                    )
                    _events.send(WizardEvent.Info("تم التراجع عن آخر إجابة"))
                }
                .onFailure { e ->
                    _events.send(WizardEvent.Error(e.message ?: "لا توجد إجابات للتراجع عنها"))
                }
            localControls.update { it.copy(isBusy = false) }
        }
    }

    // ============ Navigation Across Ordered Sections ============
    fun advanceToSection(section: Int) {
        val target = section.coerceIn(1, 9)
        viewModelScope.launch {
            updateCurrentSection(dayId, target)
                .onFailure { e ->
                    _events.send(WizardEvent.Error(e.message ?: "تعذر الانتقال للفقرة"))
                }
        }
    }

    fun nextSection() {
        val ordered = state.value.orderedSections
        val currentId = state.value.currentSection
        if (ordered.isNotEmpty()) {
            val idx = ordered.indexOfFirst { it.id == currentId }
            val nextId = if (idx >= 0) {
                ordered.getOrNull(idx + 1)?.id
            } else {
                ordered.firstOrNull { it.id > currentId }?.id
            }
            if (nextId != null) {
                advanceToSection(nextId)
                return
            }
        } else {
            val next = currentId + 1
            if (next <= 9) {
                advanceToSection(next)
                return
            }
        }
    }

    fun previousSection() {
        val ordered = state.value.orderedSections
        val currentId = state.value.currentSection
        if (ordered.isNotEmpty()) {
            val idx = ordered.indexOfFirst { it.id == currentId }
            val prevId = if (idx > 0) {
                ordered.getOrNull(idx - 1)?.id
            } else {
                ordered.lastOrNull { it.id < currentId }?.id
            }
            if (prevId != null) {
                advanceToSection(prevId)
                return
            }
        } else {
            val prev = currentId - 1
            if (prev >= 1) {
                advanceToSection(prev)
            }
        }
    }

    fun switchActiveTeamByName(teamName: String) {
        val teams = state.value.teams
        val target = teams.firstOrNull { it.name.equals(teamName.trim(), ignoreCase = true) } ?: return
        val isTeamB = teams.getOrNull(1)?.id == target.id
        localControls.update {
            it.copy(
                s1ViewingTeamB = isTeamB,
                s4TeamId = target.id
            )
        }
        _events.trySend(WizardEvent.Info("تم تبديل الفريق النشط إلى ${target.name}"))
    }

    fun adjustTeamScoreByCommittee(teamName: String, pointsDelta: Int, memberName: String) {
        val repo = teamRepository ?: return
        val safeDelta = pointsDelta.coerceIn(-500, 500)
        if (safeDelta == 0) return
        val target = state.value.teams.firstOrNull {
            it.name.equals(teamName.trim(), ignoreCase = true)
        } ?: return
        viewModelScope.launch {
            runCatching {
                val freshTeam = repo.getTeam(target.id) ?: target
                repo.updateTeam(freshTeam.copy(totalPoints = freshTeam.totalPoints + safeDelta))
                auditRepository?.log(
                    operation = "COMMITTEE_SCORE_ADJUST",
                    entityType = "team",
                    entityId = target.id.toString(),
                    details = "تعديل من $memberName: ${if (safeDelta > 0) "+$safeDelta" else "$safeDelta"} نقطة لـ ${target.name}"
                )
            }.onSuccess {
                val sign = if (safeDelta > 0) "+$safeDelta" else "$safeDelta"
                _events.send(WizardEvent.Info("لجنة التحكيم ($memberName): $sign نقطة لـ ${target.name}"))
            }.onFailure { e ->
                _events.send(WizardEvent.Error(e.message ?: "تعذر تعديل نقاط الفريق"))
            }
        }
    }

    private data class CoreSnapshot(
        val day: Day?,
        val sections: List<Section>,
        val teams: List<Team>,
        val contestants: List<Contestant>,
        val axes: List<Axis>
    )
}
