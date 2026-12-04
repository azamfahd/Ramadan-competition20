package com.example.domain.model

sealed class ScoreEvent {
    abstract val dayId: Int
    abstract val sectionId: Int

    data class CorrectAnswer(
        override val dayId: Int,
        override val sectionId: Int,
        val questionId: Int,
        val contestantId: Int?,
        val teamId: Int?,
        val points: Int,
        val reason: String,
        val relatedAnswerId: Long? = null
    ) : ScoreEvent()

    data class WrongAnswer(
        override val dayId: Int,
        override val sectionId: Int,
        val questionId: Int,
        val contestantId: Int?,
        val teamId: Int?,
        val penalty: Int,
        val reason: String,
        val relatedAnswerId: Long? = null
    ) : ScoreEvent()

    data class TeamBonus(
        override val dayId: Int,
        override val sectionId: Int,
        val teamId: Int,
        val points: Int,
        val reason: String,
        val relatedAnswerId: Long? = null
    ) : ScoreEvent()

    data class Transfer(
        override val dayId: Int,
        override val sectionId: Int,
        val fromTeamId: Int,
        val toTeamId: Int,
        val points: Int,
        val reason: String,
        val relatedAnswerId: Long? = null
    ) : ScoreEvent()

    data class ManualAdjustment(
        override val dayId: Int,
        override val sectionId: Int,
        val teamId: Int?,
        val contestantId: Int?,
        val delta: Int,
        val reason: String
    ) : ScoreEvent() {
        init {
            require(teamId != null || contestantId != null) {
                "ManualAdjustment يحتاج teamId أو contestantId على الأقل"
            }
        }
    }
}
