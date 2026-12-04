package com.example.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "order_submissions",
    foreignKeys = [
        ForeignKey(entity = DayEntity::class, parentColumns = ["id"], childColumns = ["day_id"], onDelete = ForeignKey.CASCADE),
        ForeignKey(entity = TeamEntity::class, parentColumns = ["id"], childColumns = ["team_id"], onDelete = ForeignKey.CASCADE)
    ],
    indices = [Index("day_id"), Index("team_id")]
)
data class OrderSubmissionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "day_id") val dayId: Int,
    @ColumnInfo(name = "section_id") val sectionId: Int,
    @ColumnInfo(name = "team_id") val teamId: Int,
    @ColumnInfo(name = "submitted_order") val submittedOrder: List<String>,
    @ColumnInfo(name = "is_correct") val isCorrect: Boolean,
    @ColumnInfo(name = "rank") val rank: Int,
    @ColumnInfo(name = "points_awarded") val pointsAwarded: Int,
    @ColumnInfo(name = "created_at") val createdAt: Long = System.currentTimeMillis()
)
