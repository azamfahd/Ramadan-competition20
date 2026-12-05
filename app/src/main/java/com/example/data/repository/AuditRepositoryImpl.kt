package com.example.data.repository

import com.example.data.local.dao.AuditLogDao
import com.example.data.local.entity.AuditLogEntity
import com.example.domain.model.AuditLogEntry
import com.example.domain.repository.AuditRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class AuditRepositoryImpl(
    private val auditLogDao: AuditLogDao
) : AuditRepository {

    override fun observeRecent(limit: Int): Flow<List<AuditLogEntry>> =
        auditLogDao.observeRecent(limit).map { list ->
            list.map {
                AuditLogEntry(
                    id = it.id,
                    operation = it.operation,
                    entityType = it.entityType,
                    entityId = it.entityId,
                    details = it.details,
                    createdAt = it.createdAt
                )
            }
        }

    override suspend fun log(
        operation: String,
        entityType: String,
        entityId: String,
        details: String
    ) {
        runCatching {
            auditLogDao.insert(
                AuditLogEntity(
                    operation = operation,
                    entityType = entityType,
                    entityId = entityId,
                    details = details
                )
            )
        }
    }

    override suspend fun clearAll() {
        auditLogDao.clearAll()
    }
}
