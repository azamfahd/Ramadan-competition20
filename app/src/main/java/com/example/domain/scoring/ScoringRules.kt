package com.example.domain.scoring

object ScoringRules {
    // الفقرة 1 — جماعية
    const val S1_CORRECT_CONTESTANT = 2
    const val S1_CORRECT_TEAM = 2
    const val S1_WRONG_CONTESTANT = -1
    const val S1_WRONG_TEAM = -1
    const val S1_ALL_ANSWERED_TEAM_BONUS = 10
    const val S1_NONE_ANSWERED_TEAM_PENALTY = -5

    // الفقرة 2 — فردية
    const val S2_CORRECT_CONTESTANT = 1
    const val S2_CORRECT_TEAM = 1
    const val S2_WRONG_CONTESTANT = -1
    const val S2_WRONG_TEAM = -1
    const val S2_FULL_SESSION_BONUS = 4
    const val S2_FULL_SESSION_PENALTY = -3

    // الفقرة 3 — محاور / تخمين
    const val S3_CORRECT_POINTS = 3
    const val S3_WRONG_TRANSFER_POINTS = 3
    const val S3_WRONG = -1

    // الفقرة 4 — الخاصة / حرة إضافية
    const val S4_CORRECT = 5
    const val S4_WRONG = -2
    const val S4_DEFAULT_WRONG_PENALTY = -1

    // الفقرة 5 — صح/خطأ
    const val S5_CORRECT = 1
    const val S5_WRONG = 0

    // الفقرة 6 — ترتيب الإجابات
    const val S6_FIRST_CORRECT_TEAM = 5
    const val S6_FIRST_CORRECT_BONUS = 1
    const val S6_SECOND_CORRECT_TEAM = 5

    // الفقرة 7 — السرعة
    const val S7_CORRECT = 2
    const val S7_WRONG = -1

    // الفقرة 8 — التحويل
    const val S8_MIN_TRANSFER = 1

    // الفقرة 9 — الختامية
    const val S9_CORRECT = 10
    const val S9_WRONG = -5

    // عام
    const val UNDO_REASON_PREFIX = "تراجع: "
}
