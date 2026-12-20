package com.example.presentation.screens.session

import com.example.domain.model.Axis
import com.example.domain.model.Contestant
import com.example.domain.model.Day
import com.example.domain.model.Question
import com.example.domain.model.Section
import com.example.domain.model.Team

enum class S1Step { PICK_AXIS, ANSWER_TEAM_A, ANSWER_TEAM_B, DONE }
enum class S2Step { PICK_CONTESTANT, PICK_QUESTION, DONE }
enum class S3Step { ANSWER_TEAM_A, ANSWER_TEAM_B, DONE }
enum class S5Team { TEAM_A, TEAM_B, DONE }

data class S1ContestantPair(
    val pairIndex: Int,
    val firstContestant: Contestant?,
    val secondContestant: Contestant?,
    val firstTeam: Team?,
    val secondTeam: Team?,
    val firstQuestion: Question?,
    val secondQuestion: Question?,
    val pickedChoiceIndex: Int? = null, // null = بانتظار الاختيار، 0 = رقم 1، 1 = رقم 2
    val firstAnswered: Boolean = false,
    val secondAnswered: Boolean = false
) {
    val isComplete: Boolean
        get() = (firstContestant == null || firstAnswered) &&
            (secondContestant == null || secondAnswered)
}

data class Section1State(
    val sectionConfig: Section? = null,
    val axes: List<Axis> = emptyList(),
    val selectedAxisId: Int? = null,
    val axisQuestionCounts: Map<Int, Int> = emptyMap(),
    val teamAQuestion: Question? = null,
    val teamBQuestion: Question? = null,
    val selectedChoiceIndex: Int = 0, // 0 = سؤال #1 ، 1 = سؤال #2
    val hasStartedSelection: Boolean = false, // true بعد أن يختار الفريق/المتسابق الرقم 1 أو 2
    val startingTeamIsB: Boolean = false,
    val activeStarterIsB: Boolean = false, // يبدل تلقائياً بين المحاور
    val isSecondTurnInAxis: Boolean = false,
    val activeFirstTeam: Team? = null,
    val activeSecondTeam: Team? = null,
    val activePairIndex: Int = 0,
    val pairs: List<S1ContestantPair> = emptyList(),
    val activePair: S1ContestantPair? = null,
    val teamA: Team? = null,
    val teamB: Team? = null,
    val teamAContestants: List<Contestant> = emptyList(),
    val teamBContestants: List<Contestant> = emptyList(),
    val answeredContestantIds: Set<Int> = emptySet(),
    val teamAAnsweredCurrentAxis: Boolean = false,
    val teamBAnsweredCurrentAxis: Boolean = false,
    val completedAxisIds: Set<Int> = emptySet(),
    val isIndividualMode: Boolean = false,
    val step: S1Step = S1Step.PICK_AXIS,
    val error: String? = null
) {
    val currentContestant: Contestant?
        get() = activePair?.let { pair ->
            if (!isSecondTurnInAxis) pair.firstContestant else pair.secondContestant
        }

    val currentActiveTeam: Team?
        get() = if (isIndividualMode && activePair != null) {
            if (!isSecondTurnInAxis) activePair.firstTeam else activePair.secondTeam
        } else {
            if (!isSecondTurnInAxis) activeFirstTeam else activeSecondTeam
        }

    val currentActiveQuestion: Question?
        get() = if (isIndividualMode && activePair != null) {
            if (!isSecondTurnInAxis) activePair.firstQuestion else activePair.secondQuestion
        } else {
            if (step == S1Step.ANSWER_TEAM_B) teamBQuestion else teamAQuestion
        }

    val allPairsComplete: Boolean
        get() = pairs.isNotEmpty() && pairs.all { it.isComplete }
}

data class Section2State(
    val sectionConfig: Section? = null,
    val allContestants: List<Contestant> = emptyList(),
    val remaining: List<Contestant> = emptyList(),
    val answeredIds: Set<Int> = emptySet(),
    val completedContestantIds: Set<Int> = emptySet(),
    val slotAnswersByContestant: Map<Int, Map<Int, Boolean>> = emptyMap(),
    val activeSlotIndex: Int = 0, // 0: حرف, 1: 3 اختيارات, 2: أمثال, 3: قرآن
    val currentContestant: Contestant? = null,
    val availableQuestions: List<Question> = emptyList(),
    val selectedQuestion: Question? = null,
    val teamAPointsInSec2: Int = 0,
    val teamBPointsInSec2: Int = 0,
    val step: S2Step = S2Step.PICK_CONTESTANT
)

data class Section3State(
    val sectionConfig: Section? = null,
    val teamAQuestion: Question? = null,
    val teamBQuestion: Question? = null,
    val teamAAnswered: Boolean = false,
    val teamBAnswered: Boolean = false,
    val step: S3Step = S3Step.ANSWER_TEAM_A,
    val teamA: Team? = null,
    val teamB: Team? = null,
    val teamAContestants: List<Contestant> = emptyList(),
    val teamBContestants: List<Contestant> = emptyList(),
    val answeredContestantIds: Set<Int> = emptySet(),
    val useCollectiveMode: Boolean = false
)

data class Section4State(
    val sectionConfig: Section? = null,
    val questions: List<Question> = emptyList(),
    val pairQuestions: List<Question> = emptyList(),
    val selectedTopic: String = "الكل",
    val selectedQuestion: Question? = null,
    val selectedPairIndex: Int? = null, // 0 = بطاقة 1، 1 = بطاقة 2
    val selectedTeam: Team? = null,
    val teams: List<Team> = emptyList(),
    val roundsCount: Int = 0,
    val lastTurnMessage: String? = null,
    val isQuestionTransferred: Boolean = false,
    val transferAttempts: Int = 0,
    val isSubmitted: Boolean = false
)

data class Section5State(
    val sectionConfig: Section? = null,
    val statements: List<Question> = emptyList(),
    val teamA: Team? = null,
    val teamB: Team? = null,
    val teamAContestants: List<Contestant> = emptyList(),
    val teamBContestants: List<Contestant> = emptyList(),
    val selectedTeamAContestantId: Int? = null,
    val selectedTeamBContestantId: Int? = null,
    val teamAAnswers: Map<Int, Boolean> = emptyMap(),
    val teamBAnswers: Map<Int, Boolean> = emptyMap(),
    val currentTeam: S5Team = S5Team.TEAM_A
)

data class Section6State(
    val sectionConfig: Section? = null,
    val question: Question? = null,
    val teamA: Team? = null,
    val teamB: Team? = null,
    val firstTeam: Team? = null,
    val firstCorrect: Boolean? = null,
    val secondCorrect: Boolean? = null,
    val firstTeamPoints: Int = 5,
    val firstTeamAllCorrectBonus: Boolean = true,
    val secondTeamPoints: Int = 4,
    val secondTeamAllCorrectBonus: Boolean = false,
    val isSubmitted: Boolean = false
)

data class Section7State(
    val sectionConfig: Section? = null,
    val questions: List<Question> = emptyList(),
    val selectedQuestion: Question? = null,
    val teamA: Team? = null,
    val teamB: Team? = null,
    val teamAEvaluated: Boolean = false,
    val teamBEvaluated: Boolean = false,
    val speedWinnerTeamId: Int? = null
)

data class Section8State(
    val sectionConfig: Section? = null,
    val questions: List<Question> = emptyList(),
    val selectedQuestion: Question? = null,
    val teamA: Team? = null,
    val teamB: Team? = null,
    val teamAEvaluated: Boolean = false,
    val teamBEvaluated: Boolean = false,
    val transferDone: Boolean = false
)

data class Section9State(
    val sectionConfig: Section? = null,
    val questions: List<Question> = emptyList(),
    val selectedQuestion: Question? = null,
    val teamA: Team? = null,
    val teamB: Team? = null,
    val teamAEvaluated: Boolean = false,
    val teamBEvaluated: Boolean = false
)

data class WizardState(
    val dayId: Int,
    val currentSection: Int = 1,
    val currentSectionObj: Section? = null,
    val currentPositionIndex: Int = 0,
    val orderedSections: List<Section> = emptyList(),
    val hasNextSection: Boolean = true,
    val nextSectionName: String? = null,
    val day: Day? = null,
    val sections: List<Section> = emptyList(),
    val teams: List<Team> = emptyList(),
    val section1: Section1State = Section1State(),
    val section2: Section2State = Section2State(),
    val section3: Section3State = Section3State(),
    val section4: Section4State = Section4State(),
    val section5: Section5State = Section5State(),
    val section6: Section6State = Section6State(),
    val section7: Section7State = Section7State(),
    val section8: Section8State = Section8State(),
    val section9: Section9State = Section9State(),
    val hasAnswersToUndo: Boolean = false,
    val isLoading: Boolean = true,
    val isBusy: Boolean = false,
    val totalSections: Int = 9,
    val defaultTimerSeconds: Int = 30,
    val soundEnabled: Boolean = true,
    val competitionName: String = "المسابقة الرمضانية",
    val organizerName: String = "حمزة الفهيدي",
    val hijriYear: String = "1447هـ"
)

sealed interface WizardEvent {
    data class Error(val message: String) : WizardEvent
    data class Info(val message: String) : WizardEvent
}
