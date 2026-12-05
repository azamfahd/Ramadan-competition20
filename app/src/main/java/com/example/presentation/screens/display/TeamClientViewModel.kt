package com.example.presentation.screens.display

import android.os.Build
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.network.LanClientRepository
import com.example.data.network.LanRemoteSnapshot
import com.example.domain.model.Team
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class TeamClientUiState(
    val hostAddress: String = "",
    val pinCode: String = "",
    val deviceName: String = Build.MODEL?.takeIf { it.isNotBlank() } ?: "هاتف رئيس الفريق",
    val availableTeams: List<Team> = emptyList(),
    val selectedTeamId: Int? = null,
    val joinedTeamName: String? = null,
    val isJoined: Boolean = false,
    val isBusy: Boolean = false,
    val snapshot: LanRemoteSnapshot? = null,
    val answerDraft: String = "",
    val statusMessage: String? = null,
    val errorMessage: String? = null
)

class TeamClientViewModel(
    private val repository: LanClientRepository
) : ViewModel() {

    private val _state = MutableStateFlow(TeamClientUiState())
    val state: StateFlow<TeamClientUiState> = _state.asStateFlow()

    private var pollingJob: Job? = null

    fun setHostAddress(value: String) {
        _state.update { it.copy(hostAddress = value, errorMessage = null) }
    }

    fun setPinCode(value: String) {
        _state.update { it.copy(pinCode = value.take(8), errorMessage = null) }
    }

    fun setDeviceName(value: String) {
        _state.update { it.copy(deviceName = value) }
    }

    fun selectTeam(teamId: Int) {
        _state.update { it.copy(selectedTeamId = teamId, errorMessage = null) }
    }

    fun setAnswerDraft(value: String) {
        _state.update { it.copy(answerDraft = value) }
    }

    fun discoverHostAndTeams() {
        val host = _state.value.hostAddress.trim()
        if (host.isBlank()) {
            _state.update { it.copy(errorMessage = "أدخل عنوان جهاز الإدارة (مثال: 192.168.43.1:8080)") }
            return
        }
        viewModelScope.launch {
            _state.update { it.copy(isBusy = true, errorMessage = null, statusMessage = null) }
            repository.fetchState(host)
                .onSuccess { snap ->
                    _state.update { cur ->
                        cur.copy(
                            isBusy = false,
                            snapshot = snap,
                            availableTeams = snap.teams,
                            selectedTeamId = cur.selectedTeamId ?: snap.teams.firstOrNull()?.id,
                            statusMessage = "تم الاتصال بجهاز الإدارة بنجاح. اختر فريقك وأدخل الرمز."
                        )
                    }
                }
                .onFailure { err ->
                    _state.update {
                        it.copy(
                            isBusy = false,
                            errorMessage = err.message ?: "تعذر الوصول إلى جهاز الإدارة"
                        )
                    }
                }
        }
    }

    fun joinSession() {
        val cur = _state.value
        val host = cur.hostAddress.trim()
        val pin = cur.pinCode.trim()
        val teamId = cur.selectedTeamId
        if (host.isBlank() || pin.isBlank() || teamId == null) {
            _state.update { it.copy(errorMessage = "تأكد من إدخال العنوان والرمز واختيار الفريق") }
            return
        }
        viewModelScope.launch {
            _state.update { it.copy(isBusy = true, errorMessage = null, statusMessage = null) }
            repository.join(host, pin, teamId, cur.deviceName.ifBlank { "هاتف رئيس الفريق" })
                .onSuccess { teamName ->
                    _state.update {
                        it.copy(
                            isBusy = false,
                            isJoined = true,
                            joinedTeamName = teamName,
                            statusMessage = "تم الانضمام باسم $teamName"
                        )
                    }
                    startPolling()
                }
                .onFailure { err ->
                    _state.update {
                        it.copy(
                            isBusy = false,
                            errorMessage = err.message ?: "فشل الانضمام للجلسة"
                        )
                    }
                }
        }
    }

    fun pressBuzzer() {
        val cur = _state.value
        val teamId = cur.selectedTeamId ?: return
        viewModelScope.launch {
            repository.buzz(cur.hostAddress, cur.pinCode, teamId)
                .onSuccess { (isFirst, rank) ->
                    _state.update {
                        it.copy(
                            statusMessage = if (isFirst) "أنت الأسرع! تم تسجيل الجرس" else "تم تسجيل الضغط في المركز #$rank",
                            errorMessage = null
                        )
                    }
                    refreshOnce()
                }
                .onFailure { err ->
                    _state.update { it.copy(errorMessage = err.message ?: "تعذر إرسال الجرس") }
                }
        }
    }

    fun submitAnswer(answerText: String, optionIndex: Int? = null) {
        val cur = _state.value
        val teamId = cur.selectedTeamId ?: return
        val clean = answerText.trim()
        if (clean.isBlank()) {
            _state.update { it.copy(errorMessage = "اكتب الإجابة أو اختر أحد الخيارات أولاً") }
            return
        }
        viewModelScope.launch {
            repository.submitAnswer(cur.hostAddress, cur.pinCode, teamId, clean, optionIndex)
                .onSuccess {
                    _state.update {
                        it.copy(
                            answerDraft = "",
                            statusMessage = "تم إرسال الإجابة: $clean",
                            errorMessage = null
                        )
                    }
                    refreshOnce()
                }
                .onFailure { err ->
                    _state.update { it.copy(errorMessage = err.message ?: "تعذر إرسال الإجابة") }
                }
        }
    }

    fun disconnect() {
        pollingJob?.cancel()
        pollingJob = null
        _state.update {
            it.copy(
                isJoined = false,
                joinedTeamName = null,
                statusMessage = null
            )
        }
    }

    private suspend fun refreshOnce() {
        val host = _state.value.hostAddress
        if (host.isBlank()) return
        repository.fetchState(host).onSuccess { snap ->
            _state.update { it.copy(snapshot = snap) }
        }
    }

    private fun startPolling() {
        pollingJob?.cancel()
        pollingJob = viewModelScope.launch {
            while (isActive && _state.value.isJoined) {
                refreshOnce()
                delay(800L)
            }
        }
    }

    override fun onCleared() {
        pollingJob?.cancel()
        super.onCleared()
    }
}
