package com.example.presentation.screens.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.domain.model.Section
import com.example.domain.model.SectionParticipationMode
import com.example.domain.usecase.session.GetSectionsUseCase
import com.example.domain.usecase.session.ReorderSectionsUseCase
import com.example.domain.usecase.session.ResetSectionsToDefaultUseCase
import com.example.domain.usecase.session.UpdateSectionUseCase
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class SectionConfigUiState(
    val sections: List<Section> = emptyList(),
    val isLoading: Boolean = true,
    val editingSection: Section? = null,
    val showResetConfirm: Boolean = false
)

sealed interface SectionConfigEvent {
    data class Message(val text: String) : SectionConfigEvent
}

class SectionConfigViewModel(
    getSections: GetSectionsUseCase,
    private val updateSection: UpdateSectionUseCase,
    private val reorderSections: ReorderSectionsUseCase,
    private val resetSectionsToDefault: ResetSectionsToDefaultUseCase
) : ViewModel() {

    private val _state = MutableStateFlow(SectionConfigUiState())
    val state: StateFlow<SectionConfigUiState> = _state.asStateFlow()

    private val _events = MutableSharedFlow<SectionConfigEvent>()
    val events: SharedFlow<SectionConfigEvent> = _events.asSharedFlow()

    init {
        viewModelScope.launch {
            getSections().collect { list ->
                val sorted = list.sortedWith(compareBy<Section> { it.sortOrder }.thenBy { it.id })
                _state.update {
                    it.copy(
                        sections = sorted,
                        isLoading = false
                    )
                }
            }
        }
    }

    fun moveUp(sectionId: Int) {
        val current = _state.value.sections
        val idx = current.indexOfFirst { it.id == sectionId }
        if (idx <= 0) return
        val mutable = current.toMutableList()
        val item = mutable.removeAt(idx)
        mutable.add(idx - 1, item)
        persistOrder(mutable.map { it.id })
    }

    fun moveDown(sectionId: Int) {
        val current = _state.value.sections
        val idx = current.indexOfFirst { it.id == sectionId }
        if (idx < 0 || idx >= current.lastIndex) return
        val mutable = current.toMutableList()
        val item = mutable.removeAt(idx)
        mutable.add(idx + 1, item)
        persistOrder(mutable.map { it.id })
    }

    private fun persistOrder(orderedIds: List<Int>) {
        viewModelScope.launch {
            reorderSections(orderedIds)
                .onFailure { err ->
                    _events.emit(SectionConfigEvent.Message(err.message ?: "تعذر حفظ الترتيب"))
                }
        }
    }

    fun toggleEnabled(section: Section) {
        val enabledCount = _state.value.sections.count { it.isEnabled }
        if (section.isEnabled && enabledCount <= 1) {
            viewModelScope.launch {
                _events.emit(SectionConfigEvent.Message("يجب إبقاء فقرة واحدة مفعّلة على الأقل"))
            }
            return
        }
        viewModelScope.launch {
            updateSection(section.copy(isEnabled = !section.isEnabled))
                .onSuccess {
                    val statusMsg = if (!section.isEnabled) "تم تفعيل «${section.name}»" else "تم تعطيل «${section.name}»"
                    _events.emit(SectionConfigEvent.Message(statusMsg))
                }
                .onFailure { err ->
                    _events.emit(SectionConfigEvent.Message(err.message ?: "تعذر تحديث حالة الفقرة"))
                }
        }
    }

    fun setParticipationMode(section: Section, mode: SectionParticipationMode) {
        if (section.participationMode == mode) return
        viewModelScope.launch {
            updateSection(section.copy(participationMode = mode))
                .onSuccess {
                    _events.emit(SectionConfigEvent.Message("تم تحويل «${section.name}» إلى: ${mode.labelAr}"))
                }
                .onFailure { err ->
                    _events.emit(SectionConfigEvent.Message(err.message ?: "تعذر تحديث نمط الفقرة"))
                }
        }
    }

    fun openEditDialog(section: Section) {
        _state.update { it.copy(editingSection = section) }
    }

    fun dismissEditDialog() {
        _state.update { it.copy(editingSection = null) }
    }

    fun saveEditedSection(updated: Section) {
        val cleanName = updated.name.trim()
        if (cleanName.isBlank()) {
            viewModelScope.launch {
                _events.emit(SectionConfigEvent.Message("اسم الفقرة لا يمكن أن يكون فارغاً"))
            }
            return
        }
        val normalizedPenalty = if (updated.wrongPenalty > 0) -updated.wrongPenalty else updated.wrongPenalty
        val finalSection = updated.copy(
            name = cleanName,
            description = updated.description.trim(),
            correctPoints = updated.correctPoints.coerceIn(0, 50),
            wrongPenalty = normalizedPenalty.coerceIn(-50, 0),
            guideText = updated.guideText.trim(),
            requirementsText = updated.requirementsText.trim()
        )
        viewModelScope.launch {
            updateSection(finalSection)
                .onSuccess {
                    _state.update { it.copy(editingSection = null) }
                    _events.emit(SectionConfigEvent.Message("تم حفظ إعدادات «${finalSection.name}»"))
                }
                .onFailure { err ->
                    _events.emit(SectionConfigEvent.Message(err.message ?: "تعذر حفظ التعديلات"))
                }
        }
    }

    fun requestResetDefaults() {
        _state.update { it.copy(showResetConfirm = true) }
    }

    fun dismissResetDefaults() {
        _state.update { it.copy(showResetConfirm = false) }
    }

    fun confirmResetDefaults() {
        viewModelScope.launch {
            resetSectionsToDefault()
                .onSuccess {
                    _state.update { it.copy(showResetConfirm = false) }
                    _events.emit(SectionConfigEvent.Message("تمت استعادة ترتيب وإعدادات خطة حمزة الفهيدي المعتمدة"))
                }
                .onFailure { err ->
                    _state.update { it.copy(showResetConfirm = false) }
                    _events.emit(SectionConfigEvent.Message(err.message ?: "تعذر استعادة الإعدادات الافتراضية"))
                }
        }
    }
}
