package com.example.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "sections")
data class SectionEntity(
    @PrimaryKey val id: Int,
    @ColumnInfo(name = "name") val name: String,
    @ColumnInfo(name = "description") val description: String,
    @ColumnInfo(name = "type") val type: String,
    @ColumnInfo(name = "sort_order", defaultValue = "1") val sortOrder: Int = id,
    @ColumnInfo(name = "is_enabled", defaultValue = "1") val isEnabled: Boolean = true,
    @ColumnInfo(name = "participation_mode", defaultValue = "COLLECTIVE") val participationMode: String = "COLLECTIVE",
    @ColumnInfo(name = "correct_points", defaultValue = "1") val correctPoints: Int = 1,
    @ColumnInfo(name = "wrong_penalty", defaultValue = "-1") val wrongPenalty: Int = -1,
    @ColumnInfo(name = "guide_text", defaultValue = "") val guideText: String = "",
    @ColumnInfo(name = "requirements_text", defaultValue = "") val requirementsText: String = ""
)
