package com.example.domain.repository

import com.example.domain.model.Day
import com.example.domain.model.DayStatus
import com.example.domain.model.Section
import kotlinx.coroutines.flow.Flow

interface DayRepository {
    fun observeDays(): Flow<List<Day>>
    fun observeDay(id: Int): Flow<Day?>
    fun observeSections(): Flow<List<Section>>
    suspend fun getDay(id: Int): Day?
    suspend fun updateDayStatus(dayId: Int, status: DayStatus)
    suspend fun updateCurrentSection(dayId: Int, section: Int)
    suspend fun updateSessionAxis(dayId: Int, axisId: Int?)
    suspend fun updateSection(section: Section)
    suspend fun reorderSections(orderedIds: List<Int>)
    suspend fun resetSectionsToDefault()
}
