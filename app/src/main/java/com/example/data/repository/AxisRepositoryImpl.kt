package com.example.data.repository

import com.example.data.local.dao.AxisDao
import com.example.data.mapper.AxisMapper
import com.example.domain.model.Axis
import com.example.domain.repository.AxisRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class AxisRepositoryImpl(
    private val dao: AxisDao,
    private val mapper: AxisMapper
) : AxisRepository {

    override fun observeAxes(): Flow<List<Axis>> =
        dao.observeAll().map { list -> list.map(mapper::toDomain) }

    override suspend fun getAxis(id: Int): Axis? =
        dao.getById(id)?.let(mapper::toDomain)

    override suspend fun findByName(name: String): Axis? =
        dao.findByName(name)?.let(mapper::toDomain)

    override suspend fun addAxis(axis: Axis): Long =
        dao.insert(mapper.toEntity(axis))

    override suspend fun updateAxis(axis: Axis) =
        dao.update(mapper.toEntity(axis))

    override suspend fun deleteAxis(id: Int) =
        dao.deleteById(id)
}
