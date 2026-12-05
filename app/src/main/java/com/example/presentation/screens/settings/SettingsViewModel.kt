package com.example.presentation.screens.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.domain.model.AppSettings
import com.example.domain.model.ThemeMode
import com.example.domain.usecase.settings.GetSettingsUseCase
import com.example.domain.usecase.settings.ResetSessionDataUseCase
import com.example.domain.usecase.settings.UpdateSettingsUseCase
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface SettingsEvent {
    data class Info(val text: String) : SettingsEvent
    data class Error(val text: String) : SettingsEvent
}

class SettingsViewModel(
    getSettings: GetSettingsUseCase,
    private val updateSettings: UpdateSettingsUseCase,
    private val resetData: ResetSessionDataUseCase
) : ViewModel() {

    val settings: StateFlow<AppSettings> = getSettings()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = AppSettings()
        )

    private val _events = Channel<SettingsEvent>(Channel.BUFFERED)
    val events = _events.receiveAsFlow()

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch {
            updateSettings {
                it.copy(
                    themeMode = mode,
                    isDarkTheme = mode == ThemeMode.DARK
                )
            }
        }
    }

    fun setContestantCount(count: Int) {
        viewModelScope.launch {
            updateSettings { it.copy(contestantCount = count.coerceIn(2, 30)) }
        }
    }

    fun setSoundEnabled(enabled: Boolean) {
        viewModelScope.launch {
            updateSettings { it.copy(soundEnabled = enabled) }
        }
    }

    fun setDefaultTimerSeconds(seconds: Int) {
        viewModelScope.launch {
            updateSettings { it.copy(defaultTimerSeconds = seconds) }
        }
    }

    fun setCompetitionMetadata(name: String, organizer: String, hijriYear: String) {
        viewModelScope.launch {
            updateSettings {
                it.copy(
                    competitionName = name.trim().ifBlank { "المسابقة الرمضانية" },
                    organizerName = organizer.trim().ifBlank { "حمزة الفهيدي" },
                    hijriYear = hijriYear.trim().ifBlank { "1447هـ" }
                )
            }
            _events.send(SettingsEvent.Info("تم حفظ بيانات المسابقة"))
        }
    }

    fun resetSessionData() {
        viewModelScope.launch {
            resetData()
                .onSuccess { _events.send(SettingsEvent.Info("تم إعادة تعيين بيانات الجلسات والنقاط بنجاح")) }
                .onFailure { e -> _events.send(SettingsEvent.Error(e.message ?: "فشل حذف بيانات الجلسة")) }
        }
    }
}
