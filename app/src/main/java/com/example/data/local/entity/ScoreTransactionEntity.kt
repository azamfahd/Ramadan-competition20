package com.example.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "score_transactions",
    foreignKeys = [
        ForeignKey(entity = DayEntity::class, parentColumns = ["id"], childColumns = ["day_id"], onDelete = ForeignKey.CASCADE),
        ForeignKey(entity = TeamEntity::class, parentColumns = ["id"], childColumns = ["team_id"], onDelete = ForeignKey.SET_NULL),
        ForeignKey(entity = ContestantEntity::class, parentColumns = ["id"], childColumns = ["contestant_id"], onDelete = ForeignKey.SET_NULL)
    ],
    indices = [Index("day_id"), Index("team_id"), Index("contestant_id")]
)
data class ScoreTransactionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "day_id") val dayId: Int,
    @ColumnInfo(name = "section_id") val sectionId: Int,
    @ColumnInfo(name = "team_id") val teamId: Int?,
    @ColumnInfo(name = "contestant_id") val contestantId: Int?,
    @ColumnInfo(name = "delta") val delta: Int,
    @ColumnInfo(name = "reason") val reason: String,
    @ColumnInfo(name = "related_answer_id") val relatedAnswerId: Long? = null,
    @ColumnInfo(name = "is_reversed", defaultValue = "0") val isReversed: Boolean = false,
    @ColumnInfo(name = "created_at") val createdAt: Long = System.currentTimeMillis()
)
