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
import com.example.domain.model.Team
import com.example.domain.repository.AuditRepository
import com.example.domain.usecase.axis.GetAxesUseCase
import com.example.domain.usecase.contestant.GetContestantsUseCase
import com.example.domain.usecase.question.GetQuestionsUseCase
import com.example.domain.usecase.session.GetAnswersForDayUseCase
import com.example.domain.usecase.session.GetDayUseCase
import com.example.domain.usecase.session.GetSectionsUseCase
import com.example.domain.usecase.session.StartDayUseCase
import com.example.domain.usecase.session.SubmitSection3AnswerUseCase
import com.example.domain.usecase.session.SubmitSection4AnswerUseCase
import com.example.domain.usecase.session.SubmitSection5BatchUseCase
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
    private val auditRepository: AuditRepository? = null
) : ViewModel() {

    private data class LocalControls(
        val s1ViewingTeamB: Boolean = false,
        val s1Error: String? = null,
        val s2ContestantId: Int? = null,
        val s2QuestionId: Int? = null,
        val s4QuestionId: Int? = null,
        val s4TeamId: Int? = null,
        val s5TeamAAnswers: Map<Int, Boolean> = emptyMap(),
        val s5TeamBAnswers: Map<Int, Boolean> = emptyMap(),
        val s6FirstTeamId: Int? = null,
        val s6FirstCorrect: Boolean? = null,
        val s6SecondCorrect: Boolean? = null,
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

        // -------- Section 1 --------
        val s1Questions = prioritized(1)
        val axisQuestionCounts = s1Questions
            .mapNotNull { it.axisId }
            .groupingBy { it }
            .eachCount()
        val selectedAxisId = day?.sessionAxisId
        val axisQuestions = if (selectedAxisId != null) {
            s1Questions.filter { it.axisId == selectedAxisId }
        } else {
            emptyList()
        }
        val s1AnsweredIds = answers
            .filter { it.sectionId == 1 }
            .mapNotNull { it.contestantId }
            .toSet()
        val teamBHasAnyAnswer = teamBContestants.any { it.id in s1AnsweredIds }
        val teamAAllAnswered = teamAContestants.isNotEmpty() &&
            teamAContestants.all { it.id in s1AnsweredIds }
        val s1Step = when {
            selectedAxisId == null || axisQuestions.size < 2 -> S1Step.PICK_AXIS
            controls.s1ViewingTeamB || teamBHasAnyAnswer || teamAAllAnswered -> {
                if (controls.s1ViewingTeamB || teamBHasAnyAnswer) S1Step.ANSWER_TEAM_B else S1Step.ANSWER_TEAM_A
            }
            else -> S1Step.ANSWER_TEAM_A
        }
        val section1State = Section1State(
            axes = core.axes,
            selectedAxisId = selectedAxisId,
            axisQuestionCounts = axisQuestionCounts,
            teamAQuestion = axisQuestions.getOrNull(0),
            teamBQuestion = axisQuestions.getOrNull(1),
            teamA = teamA,
            teamB = teamB,
            teamAContestants = teamAContestants,
            teamBContestants = teamBContestants,
            answeredContestantIds = s1AnsweredIds,
            step = s1Step,
            error = controls.s1Error
        )

        // -------- Section 2 --------
        val allContestantsSorted = (teamAContestants + teamBContestants)
            .ifEmpty { core.contestants.sortedBy { it.displayNumber } }
        val s2AnsweredIds = answers
            .filter { it.sectionId == 2 }
            .mapNotNull { it.contestantId }
            .toSet()
        val s2Remaining = allContestantsSorted.filter { it.id !in s2AnsweredIds }
        val currentS2Contestant = controls.s2ContestantId?.let { cid ->
            s2Remaining.firstOrNull { it.id == cid }
        }
        val s2AssignedIds = assignments.filter { it.sectionId == 2 }.map { it.questionId }.toSet()
        val orderedS2Questions = questions.sortedWith(
            compareBy<Question> { if (it.id in s2AssignedIds) 0 else 1 }
                .thenBy { if (it.sectionId == 2) 0 else 1 }
                .thenBy { if (it.questionType == QuestionType.QURAN && it.sectionId != 8) 0 else 1 }
                .thenBy { if (it.questionType == QuestionType.QURAN) 0 else 1 }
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
        val section2State = Section2State(
            allContestants = allContestantsSorted,
            remaining = s2Remaining,
            answeredIds = s2AnsweredIds,
            currentContestant = currentS2Contestant,
            availableQuestions = orderedS2Questions,
            selectedQuestion = selectedS2Question,
            step = s2Step
        )

        // -------- Section 3 --------
        val q3 = prioritized(3, fallbackAll = true)
        val s3Answers = answers.filter { it.sectionId == 3 }
        val s3TeamAAnswered = teamA != null && s3Answers.any { it.teamId == teamA.id }
        val s3TeamBAnswered = teamB != null && s3Answers.any { it.teamId == teamB.id }
        val s3Step = when {
            !s3TeamAAnswered -> S3Step.ANSWER_TEAM_A
            !s3TeamBAnswered -> S3Step.ANSWER_TEAM_B
            else -> S3Step.DONE
        }
        val section3State = Section3State(
            teamAQuestion = q3.getOrNull(0),
            teamBQuestion = q3.getOrNull(1) ?: q3.getOrNull(0),
            teamAAnswered = s3TeamAAnswered,
            teamBAnswered = s3TeamBAnswered,
            step = s3Step,
            teamA = teamA,
            teamB = teamB
        )

        // -------- Section 4 --------
        val q4 = prioritized(4, fallbackAll = true)
        val s4Submitted = answers.any { it.sectionId == 4 }
        val section4State = Section4State(
            questions = q4,
            selectedQuestion = controls.s4QuestionId?.let { qid -> q4.firstOrNull { it.id == qid } },
            selectedTeam = controls.s4TeamId?.let { tid -> teams.firstOrNull { it.id == tid } },
            teams = teams,
            isSubmitted = s4Submitted
        )

        // -------- Section 5 --------
        val q5 = prioritized(5).ifEmpty { questions.sortedBy { it.id }.take(3) }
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
            statements = q5,
            teamA = teamA,
            teamB = teamB,
            teamAAnswers = s5SavedTeamA + controls.s5TeamAAnswers,
            teamBAnswers = s5SavedTeamB + controls.s5TeamBAnswers,
            currentTeam = s5CurrentTeam
        )

        // -------- Section 6 --------
        val q6 = prioritized(6, fallbackAll = true)
        val s6Submitted = answers.count { it.sectionId == 6 } >= 2
        val section6State = Section6State(
            question = q6.firstOrNull(),
            teamA = teamA,
            teamB = teamB,
            firstTeam = controls.s6FirstTeamId?.let { tid -> teams.firstOrNull { it.id == tid } },
            firstCorrect = controls.s6FirstCorrect,
            secondCorrect = controls.s6SecondCorrect,
            isSubmitted = s6Submitted
        )

        // -------- Section 7 (Shared + Speed) --------
        val q7 = prioritized(7, fallbackAll = true)
        val s7Answers = answers.filter { it.sectionId == 7 }
        val section7State = Section7State(
            questions = q7,
            selectedQuestion = controls.s7QuestionId?.let { qid -> q7.firstOrNull { it.id == qid } } ?: q7.firstOrNull(),
            teamA = teamA,
            teamB = teamB,
            teamAEvaluated = teamA != null && s7Answers.any { it.teamId == teamA.id },
            teamBEvaluated = teamB != null && s7Answers.any { it.teamId == teamB.id },
            speedWinnerTeamId = controls.s7SpeedWinnerTeamId
        )

        // -------- Section 8 (Quranic Collective + Optional Transfer) --------
        val q8 = prioritized(8, fallbackAll = true)
        val s8Answers = answers.filter { it.sectionId == 8 }
        val section8State = Section8State(
            questions = q8,
            selectedQuestion = controls.s8QuestionId?.let { qid -> q8.firstOrNull { it.id == qid } } ?: q8.firstOrNull(),
            teamA = teamA,
            teamB = teamB,
            teamAEvaluated = teamA != null && s8Answers.any { it.teamId == teamA.id },
            teamBEvaluated = teamB != null && s8Answers.any { it.teamId == teamB.id },
            transferDone = controls.s8TransferDone
        )

        // -------- Section 9 (Final Open) --------
        val q9 = prioritized(9, fallbackAll = true)
        val s9Answers = answers.filter { it.sectionId == 9 }
        val section9State = Section9State(
            questions = q9,
            selectedQuestion = controls.s9QuestionId?.let { qid -> q9.firstOrNull { it.id == qid } } ?: q9.firstOrNull(),
            teamA = teamA,
            teamB = teamB,
            teamAEvaluated = teamA != null && s9Answers.any { it.teamId == teamA.id },
            teamBEvaluated = teamB != null && s9Answers.any { it.teamId == teamB.id }
        )

        WizardState(
            dayId = dayId,
            currentSection = day?.currentSection?.coerceIn(1, 9) ?: 1,
            day = day,
            sections = core.sections,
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
            defaultTimerSeconds = settings.defaultTimerSeconds.coerceIn(5, 300),
            soundEnabled = settings.soundEnabled
        )
    }.flowOn(Dispatchers.Default).stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = WizardState(dayId = dayId)
    )

    // ============ Section 1 ============
    fun selectAxis(axisId: Int) {
        val current = state.value.section1
        val count = current.axisQuestionCounts[axisId] ?: 0
        if (count < 2) {
            localControls.update {
                it.copy(s1Error = "يجب أن يحتوي هذا المحور على سؤالين على الأقل في الفقرة 1")
            }
            return
        }
        viewModelScope.launch {
            localControls.update { it.copy(isBusy = true, s1Error = null, s1ViewingTeamB = false) }
            updateSessionAxis(dayId, axisId)
                .onFailure { e -> _events.send(WizardEvent.Error(e.message ?: "تعذر حفظ المحور")) }
            localControls.update { it.copy(isBusy = false) }
        }
    }

    fun resetAxisSelection() {
        if (state.value.section1.answeredContestantIds.isNotEmpty()) {
            _events.trySend(WizardEvent.Error("لا يمكن تغيير المحور بعد تسجيل إجابات"))
            return
        }
        viewModelScope.launch {
            localControls.update { it.copy(s1ViewingTeamB = false, s1Error = null) }
            updateSessionAxis(dayId, null)
        }
    }

    fun submitSection1Answer(
        contestant: Contestant,
        teamId: Int,
        questionId: Int,
        isCorrect: Boolean
    ) {
        viewModelScope.launch {
            localControls.update { it.copy(isBusy = true) }
            submitSessionAnswer(
                dayId = dayId,
                sectionId = 1,
                questionId = questionId,
                contestantId = contestant.id,
                teamId = teamId,
                isCorrect = isCorrect
            ).onFailure { e ->
                _events.send(WizardEvent.Error(e.message ?: "فشل تسجيل الإجابة"))
            }
            localControls.update { it.copy(isBusy = false) }
        }
    }

    fun nextAfterTeamA() {
        val s1 = state.value.section1
        if (!s1.teamAContestants.all { it.id in s1.answeredContestantIds }) {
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
        if (!s1.teamBContestants.all { it.id in s1.answeredContestantIds }) {
            _events.trySend(WizardEvent.Error("يجب تسجيل إجابة كل متسابق في الفريق الثاني"))
            return
        }
        advanceToSection(2)
    }

    // ============ Section 2 ============
    fun pickSection2Contestant(contestant: Contestant) {
        localControls.update { it.copy(s2ContestantId = contestant.id, s2QuestionId = null) }
    }

    fun pickSection2Question(question: Question) {
        localControls.update { it.copy(s2QuestionId = question.id) }
    }

    fun submitSection2Answer(isCorrect: Boolean) {
        val s2 = state.value.section2
        val contestant = s2.currentContestant ?: return
        val question = s2.selectedQuestion ?: run {
            _events.trySend(WizardEvent.Error("اختر سؤالاً أولاً"))
            return
        }
        viewModelScope.launch {
            localControls.update { it.copy(isBusy = true) }
            submitSessionAnswer(
                dayId = dayId,
                sectionId = 2,
                questionId = question.id,
                contestantId = contestant.id,
                teamId = contestant.teamId,
                isCorrect = isCorrect
            ).onSuccess {
                localControls.update {
                    it.copy(isBusy = false, s2ContestantId = null, s2QuestionId = null)
                }
            }.onFailure { e ->
                localControls.update { it.copy(isBusy = false) }
                _events.send(WizardEvent.Error(e.message ?: "فشل تسجيل الإجابة"))
            }
        }
    }

    fun cancelSection2Current() {
        localControls.update { it.copy(s2ContestantId = null, s2QuestionId = null) }
    }

    fun finishSection2() = advanceToSection(3)

    // ============ Section 3 ============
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

    fun finishSection3() = advanceToSection(4)

    // ============ Section 4 ============
    fun selectSection4Question(question: Question) {
        localControls.update { it.copy(s4QuestionId = question.id) }
    }

    fun selectSection4Team(team: Team) {
        localControls.update { it.copy(s4TeamId = team.id) }
    }

    fun submitSection4(isCorrect: Boolean) {
        val s4 = state.value.section4
        val question = s4.selectedQuestion ?: return
        val team = s4.selectedTeam ?: return
        viewModelScope.launch {
            localControls.update { it.copy(isBusy = true) }
            submitSection4(dayId, question.id, team.id, isCorrect)
                .onSuccess {
                    localControls.update {
                        it.copy(isBusy = false, s4QuestionId = null, s4TeamId = null)
                    }
                }
                .onFailure { e ->
                    localControls.update { it.copy(isBusy = false) }
                    _events.send(WizardEvent.Error(e.message ?: "فشل تسجيل الإجابة"))
                }
        }
    }

    fun finishSection4() = advanceToSection(5)

    // ============ Section 5 ============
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
        val team = if (s5.currentTeam == S5Team.TEAM_A) s5.teamA else s5.teamB
        val answers = if (s5.currentTeam == S5Team.TEAM_A) s5.teamAAnswers else s5.teamBAnswers
        if (team == null || answers.isEmpty()) return

        viewModelScope.launch {
            localControls.update { it.copy(isBusy = true) }
            submitSection5(dayId, team.id, answers)
                .onFailure { e ->
                    _events.send(WizardEvent.Error(e.message ?: "فشل حفظ الإجابات"))
                }
            localControls.update { it.copy(isBusy = false) }
        }
    }

    fun finishSection5() = advanceToSection(6)

    // ============ Section 6 ============
    fun setSection6FirstTeam(team: Team) {
        localControls.update { it.copy(s6FirstTeamId = team.id) }
    }

    fun setSection6FirstCorrect(correct: Boolean) {
        localControls.update { it.copy(s6FirstCorrect = correct) }
    }

    fun setSection6SecondCorrect(correct: Boolean) {
        localControls.update { it.copy(s6SecondCorrect = correct) }
    }

    fun submitSection6() {
        val s6 = state.value.section6
        val first = s6.firstTeam ?: return
        val second = (if (s6.teamA?.id == first.id) s6.teamB else s6.teamA) ?: return
        val firstCorrect = s6.firstCorrect ?: return
        val secondCorrect = s6.secondCorrect ?: return
        val question = s6.question ?: return

        viewModelScope.launch {
            localControls.update { it.copy(isBusy = true) }
            submitSection6(dayId, question.id, first.id, firstCorrect, second.id, secondCorrect)
                .onSuccess {
                    localControls.update {
                        it.copy(
                            isBusy = false,
                            s6FirstTeamId = null,
                            s6FirstCorrect = null,
                            s6SecondCorrect = null
                        )
                    }
                }
                .onFailure { e ->
                    localControls.update { it.copy(isBusy = false) }
                    _events.send(WizardEvent.Error(e.message ?: "فشل تسجيل النتيجة"))
                }
        }
    }

    fun finishSection6() = advanceToSection(7)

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
        if (question == null) {
            _events.trySend(WizardEvent.Error("لا يوجد سؤال محدد للفقرة 7"))
            return
        }
        viewModelScope.launch {
            localControls.update { it.copy(isBusy = true) }
            val reason = if (state.value.section7.speedWinnerTeamId == teamId && isCorrect) {
                "الفقرة 7: مشترك + أفضلية السرعة"
            } else {
                "الفقرة 7: السؤال المشترك"
            }
            useCase(dayId, question.id, teamId, isCorrect, pointsAwarded, reason)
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

    fun finishSection7() = advanceToSection(8)

    // ============ Section 8 (Quranic Collective + Optional Transfer) ============
    fun selectSection8Question(question: Question) {
        localControls.update { it.copy(s8QuestionId = question.id) }
    }

    fun submitSection8Team(teamId: Int, isCorrect: Boolean, pointsAwarded: Int) {
        val question = state.value.section8.selectedQuestion ?: state.value.section8.questions.firstOrNull()
        val useCase = submitSection8Quran ?: return
        if (question == null) {
            _events.trySend(WizardEvent.Error("لا يوجد سؤال قرآني محدد"))
            return
        }
        viewModelScope.launch {
            localControls.update { it.copy(isBusy = true) }
            useCase(dayId, question.id, teamId, isCorrect, pointsAwarded)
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

    fun finishSection8() = advanceToSection(9)

    // ============ Section 9 (Final Open) ============
    fun selectSection9Question(question: Question) {
        localControls.update { it.copy(s9QuestionId = question.id) }
    }

    fun submitSection9Team(teamId: Int, isCorrect: Boolean, pointsAwarded: Int, notes: String) {
        val question = state.value.section9.selectedQuestion ?: state.value.section9.questions.firstOrNull()
        val useCase = submitSection9 ?: return
        if (question == null) {
            _events.trySend(WizardEvent.Error("لا يوجد سؤال ختامي محدد"))
            return
        }
        viewModelScope.launch {
            localControls.update { it.copy(isBusy = true) }
            val reason = if (notes.isBlank()) "الفقرة 9 الختامية" else "الفقرة 9: $notes"
            useCase(dayId, question.id, teamId, isCorrect, pointsAwarded, reason)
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

    // ============ Navigation Across Sections ============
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
        val next = state.value.currentSection + 1
        if (next <= 9) {
            advanceToSection(next)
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
