package com.example.domain.model

enum class SectionType(val labelAr: String) {
    COLLECTIVE("الفقرة الجماعية (5 محاور)"),
    INDIVIDUAL("الفقرة الفردية (4 أسئلة/متسابق)"),
    AXES("فقرة التخمين"),
    SPECIAL("جماعية المحاور وتبادل الدور"),
    TRUE_FALSE("صح أم خطأ — السرعة"),
    ORDERING("فقرة الترتيب (10 عناصر)"),
    SPEED("السؤال المشترك"),
    QURAN_COLLECTIVE("الفقرة القرآنية الجماعية"),
    TRANSFER("الفقرة القرآنية والتحويل"),
    FINAL("السؤال الختامي المفتوح");

    companion object {
        fun fromDb(value: String): SectionType =
            entries.firstOrNull { it.name.equals(value, ignoreCase = true) } ?: COLLECTIVE
    }
}
