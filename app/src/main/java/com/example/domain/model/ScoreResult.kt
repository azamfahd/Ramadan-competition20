package com.example.domain.model

sealed class ScoreResult {
    data class Success(
        val transactions: List<ScoreTransaction>
    ) : ScoreResult() {
        val totalDelta: Int get() = transactions.sumOf { it.delta }
    }

    data class Failure(
        val message: String,
        val cause: Throwable? = null
    ) : ScoreResult()
}
