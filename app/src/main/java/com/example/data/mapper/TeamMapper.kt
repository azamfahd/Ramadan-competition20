package com.example.data.mapper

import com.example.data.local.entity.TeamEntity
import com.example.domain.model.Team

class TeamMapper {
    fun toDomain(entity: TeamEntity): Team = Team(
        id = entity.id,
        name = entity.name,
        color = entity.color,
        totalPoints = entity.totalPoints
    )

    fun toEntity(domain: Team): TeamEntity = TeamEntity(
        id = domain.id,
        name = domain.name,
        color = domain.color,
        totalPoints = domain.totalPoints
    )
}
