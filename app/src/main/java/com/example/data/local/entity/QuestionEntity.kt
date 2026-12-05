package com.example.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "questions",
    foreignKeys = [
        ForeignKey(
            entity = SectionEntity::class,
            parentColumns = ["id"],
            childColumns = ["section_id"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("section_id"), Index("axis_id")]
)
data class QuestionEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    @ColumnInfo(name = "section_id") val sectionId: Int,
    @ColumnInfo(name = "axis_id") val axisId: Int? = null,
    @ColumnInfo(name = "text") val text: String,
    @ColumnInfo(name = "answer") val answer: String,
    @ColumnInfo(name = "options") val options: List<String> = emptyList(),
    @ColumnInfo(name = "difficulty", defaultValue = "1") val difficulty: Int = 1,
    @ColumnInfo(name = "points", defaultValue = "1") val points: Int = 1,
    @ColumnInfo(name = "is_used", defaultValue = "0") val isUsed: Boolean = false,
    @ColumnInfo(name = "question_type", defaultValue = "DIRECT") val questionType: String = "DIRECT",
    @ColumnInfo(name = "category", defaultValue = "منوعات") val category: String = "منوعات",
    @ColumnInfo(name = "correct_option_index") val correctOptionIndex: Int? = null,
    @ColumnInfo(name = "required_letter") val requiredLetter: String? = null,
    @ColumnInfo(name = "surah_name") val surahName: String? = null,
    @ColumnInfo(name = "ayah_number") val ayahNumber: String? = null,
    @ColumnInfo(name = "explanation") val explanation: String? = null,
    @ColumnInfo(name = "source_reference") val sourceReference: String? = null,
    @ColumnInfo(name = "is_archived", defaultValue = "0") val isArchived: Boolean = false
)
