package com.example.data.repository

import com.example.data.local.dao.DayDao
import com.example.data.local.dao.SectionDao
import com.example.data.mapper.DayMapper
import com.example.data.mapper.toDomain
import com.example.data.mapper.toEntity
import com.example.domain.model.Day
import com.example.domain.model.DayStatus
import com.example.domain.model.Section
import com.example.domain.model.SectionDefaults
import com.example.domain.repository.DayRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class DayRepositoryImpl(
    private val dayDao: DayDao,
    private val sectionDao: SectionDao,
    private val mapper: DayMapper = DayMapper()
) : DayRepository {
    override fun observeDays(): Flow<List<Day>> =
        dayDao.observeAll().map { list -> list.map(mapper::toDomain) }

    override fun observeDay(id: Int): Flow<Day?> =
        dayDao.observeById(id).map { it?.let(mapper::toDomain) }

    override fun observeSections(): Flow<List<Section>> =
        sectionDao.observeAll().map { list -> list.map { it.toDomain() } }

    override suspend fun getDay(id: Int): Day? =
        dayDao.getById(id)?.let(mapper::toDomain)

    override suspend fun updateDayStatus(dayId: Int, status: DayStatus) {
        val now = System.currentTimeMillis()
        when (status) {
            DayStatus.IN_PROGRESS -> dayDao.startDay(dayId, status.dbValue, now)
            DayStatus.COMPLETED -> dayDao.finishDay(dayId, status.dbValue, now)
            DayStatus.PENDING -> dayDao.updateStatus(dayId, status.dbValue)
        }
    }

    override suspend fun updateCurrentSection(dayId: Int, section: Int) {
        dayDao.updateCurrentSection(dayId, section)
    }

    override suspend fun updateSessionAxis(dayId: Int, axisId: Int?) {
        dayDao.updateSessionAxis(dayId, axisId)
    }

    override suspend fun updateSection(section: Section) {
        sectionDao.update(section.toEntity())
    }

    override suspend fun reorderSections(orderedIds: List<Int>) {
        val existing = sectionDao.getAll().associateBy { it.id }
        val updated = orderedIds.mapIndexedNotNull { index, id ->
            existing[id]?.copy(sortOrder = index + 1)
        }
        val remaining = existing.values
            .filter { it.id !in orderedIds }
            .sortedBy { it.sortOrder }
            .mapIndexed { idx, entity -> entity.copy(sortOrder = updated.size + idx + 1) }
        sectionDao.updateAll(updated + remaining)
    }

    override suspend fun resetSectionsToDefault() {
        sectionDao.insertAll(SectionDefaults.defaultSections.map { it.toEntity() })
    }
}
