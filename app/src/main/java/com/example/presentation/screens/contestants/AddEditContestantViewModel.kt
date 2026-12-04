package com.example.presentation.screens.contestants

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.domain.model.Contestant
import com.example.domain.usecase.contestant.AddContestantUseCase
import com.example.domain.usecase.contestant.GetContestantUseCase
import com.example.domain.usecase.contestant.UpdateContestantUseCase
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class AddEditContestantUiState(
    val name: String = "",
    val isLeader: Boolean = false,
    val isLoading: Boolean = false,
    val isSaving: Boolean = false,
    val nameError: String? = null,
    val isEditMode: Boolean = false
)

sealed interface AddEditContestantEvent {
    data object Saved : AddEditContestantEvent
    data class Error(val message: String) : AddEditContestantEvent
}

class AddEditContestantViewModel(
    private val teamId: Int,
    private val contestantId: Int?,
    private val getContestant: GetContestantUseCase,
    private val addContestant: AddContestantUseCase,
    private val updateContestant: UpdateContestantUseCase
) : ViewModel() {

    private val editMode = contestantId != null && contestantId > 0
    private var loadedContestant: Contestant? = null

    private val _uiState = MutableStateFlow(
        AddEditContestantUiState(
            isLoading = editMode,
            isEditMode = editMode
        )
    )
    val uiState: StateFlow<AddEditContestantUiState> = _uiState.asStateFlow()

    private val _events = Channel<AddEditContestantEvent>(Channel.BUFFERED)
    val events = _events.receiveAsFlow()

    init {
        if (editMode && contestantId != null) {
            viewModelScope.launch {
                val contestant = getContestant(contestantId).filterNotNull().first()
                loadedContestant = contestant
                _uiState.update {
                    it.copy(
                        name = contestant.name,
                        isLeader = contestant.isLeader,
                        isLoading = false
                    )
                }
            }
        }
    }

    fun onNameChanged(name: String) {
        _uiState.update { it.copy(name = name, nameError = null) }
    }

    fun onLeaderChanged(isLeader: Boolean) {
        _uiState.update { it.copy(isLeader = isLeader) }
    }

    fun save() {
        val current = _uiState.value
        val trimmedName = current.name.trim()
        if (trimmedName.isBlank()) {
            _uiState.update { it.copy(nameError = "اسم المتسابق مطلوب") }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isSaving = true) }
            val result: Result<Any> = if (editMode) {
                val base = loadedContestant
                if (base == null) {
                    Result.failure(IllegalStateException("تعذر تحميل بيانات المتسابق"))
                } else {
                    updateContestant(
                        base.copy(
                            name = trimmedName,
                            isLeader = current.isLeader
                        )
                    )
                }
            } else {
                addContestant(
                    teamId = teamId,
                    name = trimmedName,
                    isLeader = current.isLeader
                )
            }
            _uiState.update { it.copy(isSaving = false) }
            result
                .onSuccess { _events.send(AddEditContestantEvent.Saved) }
                .onFailure { err ->
                    _events.send(AddEditContestantEvent.Error(err.message ?: "تعذر حفظ بيانات المتسابق"))
                }
        }
    }
}
