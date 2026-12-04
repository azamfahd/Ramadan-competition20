package com.example.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "contestants",
    foreignKeys = [
        ForeignKey(
            entity = TeamEntity::class,
            parentColumns = ["id"],
            childColumns = ["team_id"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("team_id")]
)
data class ContestantEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    @ColumnInfo(name = "name") val name: String,
    @ColumnInfo(name = "team_id") val teamId: Int,
    @ColumnInfo(name = "display_number", defaultValue = "1") val displayNumber: Int = 1,
    @ColumnInfo(name = "is_leader", defaultValue = "0") val isLeader: Boolean = false,
    @ColumnInfo(name = "total_points", defaultValue = "0") val totalPoints: Int = 0,
    @ColumnInfo(name = "is_active", defaultValue = "1") val isActive: Boolean = true
)
