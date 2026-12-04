package com.example.data.mapper

import com.example.data.local.entity.ContestantEntity
import com.example.domain.model.Contestant

class ContestantMapper {
    fun toDomain(entity: ContestantEntity): Contestant = Contestant(
        id = entity.id,
        teamId = entity.teamId,
        name = entity.name,
        displayNumber = entity.displayNumber,
        isLeader = entity.isLeader,
        totalPoints = entity.totalPoints,
        isActive = entity.isActive
    )

    fun toEntity(domain: Contestant): ContestantEntity = ContestantEntity(
        id = domain.id,
        teamId = domain.teamId,
        name = domain.name,
        displayNumber = domain.displayNumber,
        isLeader = domain.isLeader,
        totalPoints = domain.totalPoints,
        isActive = domain.isActive
    )
}
