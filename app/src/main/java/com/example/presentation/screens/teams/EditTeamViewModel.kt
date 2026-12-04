package com.example.presentation.screens.teams

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.domain.model.Team
import com.example.domain.usecase.team.GetTeamUseCase
import com.example.domain.usecase.team.UpdateTeamUseCase
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class EditTeamUiState(
    val team: Team? = null,
    val name: String = "",
    val color: String = "#0B6E4F",
    val isLoading: Boolean = true,
    val isSaving: Boolean = false,
    val nameError: String? = null
)

sealed interface EditTeamEvent {
    data object Saved : EditTeamEvent
    data class Error(val message: String) : EditTeamEvent
}

class EditTeamViewModel(
    private val teamId: Int,
    private val getTeam: GetTeamUseCase,
    private val updateTeam: UpdateTeamUseCase
) : ViewModel() {

    private val _uiState = MutableStateFlow(EditTeamUiState())
    val uiState: StateFlow<EditTeamUiState> = _uiState.asStateFlow()

    private val _events = Channel<EditTeamEvent>(Channel.BUFFERED)
    val events = _events.receiveAsFlow()

    init {
        viewModelScope.launch {
            val loadedTeam = getTeam(teamId).filterNotNull().first()
            _uiState.update {
                it.copy(
                    team = loadedTeam,
                    name = loadedTeam.name,
                    color = loadedTeam.color,
                    isLoading = false
                )
            }
        }
    }

    fun onNameChanged(name: String) {
        _uiState.update { it.copy(name = name, nameError = null) }
    }

    fun onColorChanged(colorHex: String) {
        _uiState.update { it.copy(color = colorHex) }
    }

    fun save() {
        val current = _uiState.value
        val trimmedName = current.name.trim()
        if (trimmedName.isBlank()) {
            _uiState.update { it.copy(nameError = "اسم الفريق لا يمكن أن يكون فارغاً") }
            return
        }
        val baseTeam = current.team ?: return

        viewModelScope.launch {
            _uiState.update { it.copy(isSaving = true) }
            val result = updateTeam(
                baseTeam.copy(
                    name = trimmedName,
                    color = current.color
                )
            )
            _uiState.update { it.copy(isSaving = false) }
            result
                .onSuccess { _events.send(EditTeamEvent.Saved) }
                .onFailure { err ->
                    _events.send(EditTeamEvent.Error(err.message ?: "تعذر حفظ بيانات الفريق"))
                }
        }
    }
}
