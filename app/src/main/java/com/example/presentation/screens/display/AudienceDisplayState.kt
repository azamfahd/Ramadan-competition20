package com.example.presentation.screens.display

import com.example.domain.model.Team
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

data class AudienceDisplaySnapshot(
    val competitionName: String = "المسابقة الرمضانية",
    val organizerName: String = "حمزة الفهيدي",
    val dayId: Int = 1,
    val sectionNumber: Int = 1,
    val sectionName: String = "الفقرة الجماعية",
    val questionText: String? = null,
    val questionType: String = "DIRECT",
    val options: List<String> = emptyList(),
    val requiredLetter: String? = null,
    val surahHint: String? = null,
    val revealedAnswer: String? = null,
    val showAnswer: Boolean = false,
    val timerSecondsLeft: Int = 0,
    val timerRunning: Boolean = false,
    val activeTeamName: String? = null,
    val teams: List<Team> = emptyList()
)

class AudienceDisplayStateHolder {
    private val _snapshot = MutableStateFlow(AudienceDisplaySnapshot())
    val snapshot: StateFlow<AudienceDisplaySnapshot> = _snapshot.asStateFlow()

    fun update(transform: (AudienceDisplaySnapshot) -> AudienceDisplaySnapshot) {
        _snapshot.update(transform)
    }
}
