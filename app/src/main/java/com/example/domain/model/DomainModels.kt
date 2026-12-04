package com.example.domain.model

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

data class Section(
    val id: Int,
    val name: String,
    val description: String,
    val type: SectionType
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
    val isUsed: Boolean = false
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

enum class ExportFormat { PDF, EXCEL }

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

data class AppSettings(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val isDarkTheme: Boolean = false,
    val contestantCount: Int = 12,
    val soundEnabled: Boolean = true,
    val defaultTimerSeconds: Int = 30
)
