package com.example.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "transfers",
    foreignKeys = [
        ForeignKey(entity = DayEntity::class, parentColumns = ["id"], childColumns = ["day_id"], onDelete = ForeignKey.CASCADE),
        ForeignKey(entity = TeamEntity::class, parentColumns = ["id"], childColumns = ["from_team_id"], onDelete = ForeignKey.CASCADE),
        ForeignKey(entity = TeamEntity::class, parentColumns = ["id"], childColumns = ["to_team_id"], onDelete = ForeignKey.CASCADE)
    ],
    indices = [Index("day_id"), Index("from_team_id"), Index("to_team_id")]
)
data class TransferEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "day_id") val dayId: Int,
    @ColumnInfo(name = "section_id") val sectionId: Int,
    @ColumnInfo(name = "from_team_id") val fromTeamId: Int,
    @ColumnInfo(name = "to_team_id") val toTeamId: Int,
    @ColumnInfo(name = "points") val points: Int,
    @ColumnInfo(name = "reason") val reason: String,
    @ColumnInfo(name = "related_answer_id") val relatedAnswerId: Long? = null,
    @ColumnInfo(name = "created_at") val createdAt: Long = System.currentTimeMillis()
)
