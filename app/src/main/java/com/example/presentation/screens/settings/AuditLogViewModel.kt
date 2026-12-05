package com.example.presentation.screens.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.domain.model.AuditLogEntry
import com.example.domain.repository.AuditRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class AuditLogViewModel(
    private val auditRepository: AuditRepository
) : ViewModel() {

    val entries: StateFlow<List<AuditLogEntry>> = auditRepository.observeRecent(200)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList()
        )

    fun clearAll() {
        viewModelScope.launch {
            auditRepository.clearAll()
        }
    }
}
