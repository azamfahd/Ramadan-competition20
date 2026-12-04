package com.example.domain.model

enum class SectionType(val labelAr: String) {
    COLLECTIVE("الفقرة الجماعية"),
    INDIVIDUAL("الفقرة الفردية"),
    AXES("فقرة المحاور"),
    SPECIAL("الفقرة الخاصة"),
    TRUE_FALSE("صح أم خطأ"),
    ORDERING("فقرة الترتيب"),
    SPEED("فقرة السرعة"),
    TRANSFER("تحويل النقاط"),
    FINAL("الفقرة الختامية");

    companion object {
        fun fromDb(value: String): SectionType =
            entries.firstOrNull { it.name.equals(value, ignoreCase = true) } ?: COLLECTIVE
    }
}
