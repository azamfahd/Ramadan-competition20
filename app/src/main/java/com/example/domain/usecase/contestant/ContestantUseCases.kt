package com.example.domain.usecase.contestant

import com.example.domain.model.Contestant
import com.example.domain.repository.ContestantRepository
import kotlinx.coroutines.flow.Flow

class GetContestantsUseCase(
    private val repository: ContestantRepository
) {
    operator fun invoke(): Flow<List<Contestant>> = repository.observeAll()

    operator fun invoke(teamId: Int): Flow<List<Contestant>> =
        repository.observeContestantsByTeam(teamId)
}

class GetContestantUseCase(
    private val repository: ContestantRepository
) {
    operator fun invoke(id: Int): Flow<Contestant?> = repository.observeContestant(id)
}

class AddContestantUseCase(
    private val repository: ContestantRepository
) {
    suspend operator fun invoke(
        teamId: Int,
        name: String,
        isLeader: Boolean = false
    ): Result<Long> = runCatching {
        require(name.isNotBlank()) { "اسم المتسابق مطلوب" }
        val displayNumber = repository.nextDisplayNumber(teamId)
        val newContestant = Contestant(
            teamId = teamId,
            name = name.trim(),
            displayNumber = displayNumber,
            isLeader = isLeader
        )
        val id = repository.addContestant(newContestant)
        if (isLeader) {
            repository.setLeader(teamId, id.toInt())
        }
        id
    }
}

class UpdateContestantUseCase(
    private val repository: ContestantRepository
) {
    suspend operator fun invoke(contestant: Contestant): Result<Unit> = runCatching {
        require(contestant.name.isNotBlank()) { "اسم المتسابق مطلوب" }
        repository.updateContestant(contestant)
        if (contestant.isLeader) {
            repository.setLeader(contestant.teamId, contestant.id)
        }
    }
}

class DeleteContestantUseCase(
    private val repository: ContestantRepository
) {
    suspend operator fun invoke(id: Int): Result<Unit> = runCatching {
        repository.deleteContestant(id)
    }
}

class SetLeaderUseCase(
    private val repository: ContestantRepository
) {
    suspend operator fun invoke(teamId: Int, contestantId: Int): Result<Unit> = runCatching {
        repository.setLeader(teamId, contestantId)
    }
}
