package com.example.domain.repository

import com.example.domain.model.AuditLogEntry
import kotlinx.coroutines.flow.Flow

interface AuditRepository {
    fun observeRecent(limit: Int = 200): Flow<List<AuditLogEntry>>
    suspend fun log(
        operation: String,
        entityType: String,
        entityId: String,
        details: String
    )
    suspend fun clearAll()
}
