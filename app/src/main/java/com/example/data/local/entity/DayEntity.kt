package com.example.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "days")
data class DayEntity(
    @PrimaryKey val id: Int,
    @ColumnInfo(name = "title") val title: String,
    @ColumnInfo(name = "status", defaultValue = "pending") val status: String = "pending",
    @ColumnInfo(name = "current_section", defaultValue = "1") val currentSection: Int = 1,
    @ColumnInfo(name = "session_axis_id") val sessionAxisId: Int? = null,
    @ColumnInfo(name = "started_at") val startedAt: Long? = null,
    @ColumnInfo(name = "finished_at") val finishedAt: Long? = null
)
