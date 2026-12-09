package com.example.domain.scoring

object ScoringRules {
    // الفقرة 1 — جماعية (5 محاور × سؤالين = 10 أسئلة)
    const val S1_CORRECT_CONTESTANT = 2
    const val S1_CORRECT_TEAM = 2
    const val S1_WRONG_CONTESTANT = -1
    const val S1_WRONG_TEAM = -1
    const val S1_ALL_ANSWERED_TEAM_BONUS = 10
    const val S1_NONE_ANSWERED_TEAM_PENALTY = -5
    const val S1_THEMES_COUNT = 5
    const val S1_QUESTIONS_TOTAL = 10

    // الفقرة 2 — فردية (4 أسئلة × متسابق، حتى 14 متسابق = 56 سؤالاً)
    const val S2_CORRECT_CONTESTANT = 1
    const val S2_CORRECT_TEAM = 1
    const val S2_WRONG_CONTESTANT = -1
    const val S2_WRONG_TEAM = -1
    const val S2_LETTER_WRONG_PENALTY = 0
    const val S2_FULL_SESSION_BONUS = 4
    const val S2_FULL_SESSION_PENALTY = -3
    const val S2_QUESTIONS_PER_CONTESTANT = 4
    const val S2_TEAM_MAX_7_MEMBERS = 28

    fun s2WrongPenaltyForSlot(slotIndex: Int): Int =
        if (slotIndex == 0) S2_LETTER_WRONG_PENALTY else S2_WRONG_TEAM

    // الفقرة 3 — تخمين (فردي: +1 للمتسابق والفريق، أو جماعي: +3 / نقل 3)
    const val S3_CORRECT_POINTS = 3
    const val S3_WRONG_TRANSFER_POINTS = 3
    const val S3_WRONG = -1
    const val S3_INDIVIDUAL_CORRECT = 1
    const val S3_INDIVIDUAL_WRONG = 0

    // الفقرة 4 — جماعية للمحاور (إسلاميات، تاريخ، منوعات) مع تبادل الدور
    const val S4_CORRECT = 5
    const val S4_WRONG = -2
    const val S4_DEFAULT_WRONG_PENALTY = -1
    const val S4_ROUND_CORRECT = 1
    const val S4_ROUND_WRONG = -1

    // الفقرة 5 — صح/خطأ (5 أسئلة يومياً لمتسابق السرعة)
    const val S5_CORRECT = 1
    const val S5_WRONG = 0
    const val S5_DAILY_TARGET = 5

    // الفقرة 6 — ترتيب الإجابات (10 أسئلة مخربطة، كامل مع الأسبقية 5 + 1 = 6)
    const val S6_FIRST_CORRECT_TEAM = 5
    const val S6_FIRST_CORRECT_BONUS = 1
    const val S6_SECOND_CORRECT_TEAM = 5
    const val S6_ITEMS_COUNT = 10

    // الفقرة 7 — السؤال المشترك
    const val S7_CORRECT = 2
    const val S7_WRONG = -1

    // الفقرة 8 — القرآنية الجماعية والتحويل
    const val S8_MIN_TRANSFER = 1

    // الفقرة 9 — الختامية المفتوحة
    const val S9_CORRECT = 10
    const val S9_WRONG = -5

    // عام
    const val UNDO_REASON_PREFIX = "تراجع: "
}
