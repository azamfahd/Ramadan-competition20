package com.example.domain.model

enum class DayStatus(val dbValue: String, val labelAr: String) {
    PENDING("pending", "قادم"),
    IN_PROGRESS("in_progress", "جاري"),
    COMPLETED("completed", "مكتمل");

    companion object {
        fun fromDb(value: String): DayStatus =
            entries.firstOrNull { it.dbValue.equals(value, ignoreCase = true) } ?: PENDING
    }
}
