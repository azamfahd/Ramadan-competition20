package com.example.domain.repository

import com.example.domain.model.Axis
import kotlinx.coroutines.flow.Flow

interface AxisRepository {
    fun observeAxes(): Flow<List<Axis>>
    suspend fun getAxis(id: Int): Axis?
    suspend fun findByName(name: String): Axis?
    suspend fun addAxis(axis: Axis): Long
    suspend fun updateAxis(axis: Axis)
    suspend fun deleteAxis(id: Int)
}
