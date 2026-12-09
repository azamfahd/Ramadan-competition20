package com.example.domain.model

enum class QuestionType(val labelAr: String, val hintAr: String) {
    DIRECT("مباشر", "سؤال وإجابة نصية مباشرة"),
    MCQ("اختيارات من متعدد", "سؤال مع 3 أو 4 اختيارات وتحديد الإجابة الصحيحة"),
    TRUE_FALSE("صح أم خطأ", "عبارة يُجاب عنها بصح أو خطأ"),
    LETTER("يبدأ بحرف", "سؤال تشترط إجابته البدء بحرف محدد"),
    QURAN("سؤال قرآني", "استدلال بآية وسورة من القرآن الكريم"),
    ORDERING("ترتيب", "عناصر مرتبة زمنياً أو منطقياً"),
    GUESSING("تخمين", "سؤال تخميني أو استنتاجي"),
    OPEN("مفتوح", "سؤال تحليلي واسع يُقيّم بمعايير"),
    SHARED("مشترك", "سؤال مشترك للفريقين مع إجابات مستقلة");

    companion object {
        fun fromDb(raw: String?): QuestionType =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: DIRECT
    }
}

object QuestionCategories {
    val defaults = listOf(
        "قرآن كريم",
        "إسلاميات",
        "السيرة النبوية",
        "تاريخ",
        "تاريخ اليمن",
        "أسئلة الحروف",
        "أمثال",
        "صح أم خطأ",
        "تخمين",
        "ترتيب",
        "منوعات"
    )
}

data class Team(
    val id: Int,
    val name: String,
    val color: String,
    val totalPoints: Int = 0
)

data class Contestant(
    val id: Int = 0,
    val teamId: Int,
    val name: String,
    val displayNumber: Int = 1,
    val isLeader: Boolean = false,
    val totalPoints: Int = 0,
    val isActive: Boolean = true
)

data class Day(
    val id: Int,
    val title: String,
    val status: DayStatus = DayStatus.PENDING,
    val currentSection: Int = 1,
    val sessionAxisId: Int? = null,
    val startedAt: Long? = null,
    val finishedAt: Long? = null
)

enum class SectionParticipationMode(val labelAr: String) {
    COLLECTIVE("جماعية"),
    INDIVIDUAL("فردية"),
    HYBRID("متنوعة (جماعية وفردية)");

    companion object {
        fun fromDb(raw: String?): SectionParticipationMode =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: COLLECTIVE
    }
}

data class Section(
    val id: Int,
    val name: String,
    val description: String,
    val type: SectionType,
    val sortOrder: Int = id,
    val isEnabled: Boolean = true,
    val participationMode: SectionParticipationMode = SectionParticipationMode.COLLECTIVE,
    val correctPoints: Int = 1,
    val wrongPenalty: Int = -1,
    val guideText: String = "",
    val requirementsText: String = ""
)

data class Axis(
    val id: Int = 0,
    val name: String,
    val sectionId: Int = 1
)

data class Question(
    val id: Int = 0,
    val sectionId: Int,
    val axisId: Int? = null,
    val text: String,
    val answer: String,
    val options: List<String> = emptyList(),
    val difficulty: Int = 1,
    val points: Int = 1,
    val isUsed: Boolean = false,
    val questionType: QuestionType = QuestionType.DIRECT,
    val category: String = "منوعات",
    val correctOptionIndex: Int? = null,
    val requiredLetter: String? = null,
    val surahName: String? = null,
    val ayahNumber: String? = null,
    val explanation: String? = null,
    val sourceReference: String? = null,
    val isArchived: Boolean = false
)

data class QuestionAssignment(
    val id: Long = 0,
    val dayId: Int,
    val sectionId: Int,
    val questionId: Int,
    val sequenceOrder: Int = 0,
    val isReserve: Boolean = false
)

data class AuditLogEntry(
    val id: Long = 0,
    val operation: String,
    val entityType: String,
    val entityId: String,
    val details: String,
    val createdAt: Long = System.currentTimeMillis()
)

data class SessionAnswer(
    val id: Long = 0,
    val dayId: Int,
    val sectionId: Int,
    val questionId: Int,
    val teamId: Int?,
    val contestantId: Int?,
    val isCorrect: Boolean,
    val pointsAwarded: Int,
    val createdAt: Long = System.currentTimeMillis()
)

data class ScoreTransaction(
    val id: Long = 0,
    val dayId: Int,
    val sectionId: Int,
    val teamId: Int?,
    val contestantId: Int?,
    val delta: Int,
    val reason: String,
    val relatedAnswerId: Long? = null,
    val isReversed: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

data class Transfer(
    val id: Long = 0,
    val dayId: Int,
    val sectionId: Int,
    val fromTeamId: Int,
    val toTeamId: Int,
    val points: Int,
    val reason: String,
    val relatedAnswerId: Long? = null,
    val createdAt: Long = System.currentTimeMillis()
)

data class OrderSubmission(
    val id: Long = 0,
    val dayId: Int,
    val sectionId: Int,
    val teamId: Int,
    val submittedOrder: List<String>,
    val isCorrect: Boolean,
    val rank: Int,
    val pointsAwarded: Int,
    val createdAt: Long = System.currentTimeMillis()
)

data class LeaderboardEntry(
    val rank: Int,
    val id: Int,
    val name: String,
    val teamName: String? = null,
    val colorHex: String? = null,
    val totalPoints: Int
)

enum class ThemeMode { SYSTEM, LIGHT, DARK }

enum class ExportFormat { PDF, EXCEL, CSV, JSON }

data class DayReport(
    val dayId: Int,
    val teams: List<TeamDayTotal>,
    val sections: List<SectionBreakdown>
)

data class TeamDayTotal(
    val team: Team,
    val dayPoints: Int,
    val totalPoints: Int
)

data class SectionBreakdown(
    val sectionId: Int,
    val sectionName: String,
    val teamATotal: Int,
    val teamBTotal: Int
)

data class TeamAnalytics(
    val team: Team,
    val totalAnswers: Int,
    val correctAnswers: Int,
    val wrongAnswers: Int,
    val accuracyPercent: Int,
    val winsCount: Int,
    val tiesCount: Int,
    val averageDailyPoints: Double,
    val bestDayId: Int?,
    val bestDayPoints: Int
)

data class ContestantAnalytics(
    val contestant: Contestant,
    val teamName: String,
    val totalAnswers: Int,
    val correctAnswers: Int,
    val accuracyPercent: Int,
    val bestSectionName: String?
)

data class DayScorePoint(
    val dayId: Int,
    val teamAPoints: Int,
    val teamBPoints: Int,
    val teamACumulative: Int,
    val teamBCumulative: Int
)

data class AnalyticsSummary(
    val totalQuestions: Int = 0,
    val usedQuestions: Int = 0,
    val totalAnswers: Int = 0,
    val correctAnswers: Int = 0,
    val wrongAnswers: Int = 0,
    val completedDays: Int = 0,
    val totalPointsAwarded: Int = 0,
    val teamAnalytics: List<TeamAnalytics> = emptyList(),
    val topContestants: List<ContestantAnalytics> = emptyList(),
    val dayProgression: List<DayScorePoint> = emptyList(),
    val sectionComparisons: List<SectionBreakdown> = emptyList()
)

data class AppSettings(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val isDarkTheme: Boolean = false,
    val contestantCount: Int = 14,
    val soundEnabled: Boolean = true,
    val defaultTimerSeconds: Int = 30,
    val competitionName: String = "المسابقة الرمضانية",
    val organizerName: String = "حمزة الفهيدي",
    val hijriYear: String = "1447هـ"
)
