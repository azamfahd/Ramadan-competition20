package com.example.data.mapper

import com.example.data.local.entity.AxisEntity
import com.example.domain.model.Axis

class AxisMapper {
    fun toDomain(entity: AxisEntity): Axis = Axis(
        id = entity.id,
        name = entity.name,
        sectionId = entity.sectionId
    )

    fun toEntity(domain: Axis): AxisEntity = AxisEntity(
        id = domain.id,
        name = domain.name,
        sectionId = domain.sectionId
    )
}
