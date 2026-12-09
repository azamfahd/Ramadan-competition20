package com.example.domain.model

import com.example.domain.scoring.ScoringRules

data class Section2SlotSpec(
    val slotIndex: Int,
    val titleAr: String,
    val shortTitleAr: String,
    val questionType: QuestionType?,
    val categoryHint: String,
    val correctPoints: Int,
    val wrongPenalty: Int,
    val ruleSummary: String
)

object SectionDefaults {

    val section1Themes = listOf(
        "إسلاميات",
        "إجابة تبدأ بحرف",
        "منوعات",
        "تاريخ",
        "اليمن"
    )

    val section2Slots = listOf(
        Section2SlotSpec(
            slotIndex = 0,
            titleAr = "1. سؤال الحرف",
            shortTitleAr = "حرف",
            questionType = QuestionType.LETTER,
            categoryHint = "أسئلة الحروف",
            correctPoints = ScoringRules.S2_CORRECT_TEAM,
            wrongPenalty = ScoringRules.S2_LETTER_WRONG_PENALTY,
            ruleSummary = "إجابة تبدأ بالحرف المطلوب: +1 للمتسابق والفريق • لا خصم (0) عند الخطأ"
        ),
        Section2SlotSpec(
            slotIndex = 1,
            titleAr = "2. اختيارات (3)",
            shortTitleAr = "خيارات",
            questionType = QuestionType.MCQ,
            categoryHint = "اختيارات",
            correctPoints = ScoringRules.S2_CORRECT_TEAM,
            wrongPenalty = ScoringRules.S2_WRONG_TEAM,
            ruleSummary = "سؤال مع 3 اختيارات: +1 للمتسابق والفريق • -1 لكل منهما عند الخطأ"
        ),
        Section2SlotSpec(
            slotIndex = 2,
            titleAr = "3. سؤال الأمثال",
            shortTitleAr = "أمثال",
            questionType = QuestionType.DIRECT,
            categoryHint = "أمثال",
            correctPoints = ScoringRules.S2_CORRECT_TEAM,
            wrongPenalty = ScoringRules.S2_WRONG_TEAM,
            ruleSummary = "أمثال شعبية وعربية: +1 للمتسابق والفريق • -1 لكل منهما عند الخطأ"
        ),
        Section2SlotSpec(
            slotIndex = 3,
            titleAr = "4. سؤال القرآن",
            shortTitleAr = "قرآن",
            questionType = QuestionType.QURAN,
            categoryHint = "قرآن كريم",
            correctPoints = ScoringRules.S2_CORRECT_TEAM,
            wrongPenalty = ScoringRules.S2_WRONG_TEAM,
            ruleSummary = "سؤال قرآني فردي: +1 للمتسابق والفريق • -1 لكل منهما عند الخطأ"
        )
    )

    val defaultSections: List<Section> = listOf(
        Section(
            id = 1,
            name = "الجماعية ذات الخمسة محاور",
            description = "10 أسئلة (سؤالان مختلفان في كل محور: إسلاميات، حرف، منوعات، تاريخ، اليمن)",
            type = SectionType.COLLECTIVE,
            sortOrder = 1,
            isEnabled = true,
            participationMode = SectionParticipationMode.COLLECTIVE,
            correctPoints = ScoringRules.S1_CORRECT_TEAM,
            wrongPenalty = ScoringRules.S1_WRONG_TEAM,
            guideText = "تتكون من 5 محاور (إسلاميات، يبدأ بحرف، منوعات، تاريخ، اليمن). يختار رئيس الفريق رقم 1 أو 2 في كل محور. إذا أجاب الفريق ينال +2 وإذا أخطأ يخصم -1، وبإكمال الـ 5 محاور ينال 10 نقاط أو -5.",
            requirementsText = "10 أسئلة يومياً (سؤالان لكل محور من الـ 5 محاور) + رؤساء الفريقين"
        ),
        Section(
            id = 2,
            name = "الفقرة الفردية (4 أسئلة)",
            description = "يختار المتسابق رقماً (1–14) ويُجيب عن 4 أسئلة: حرف، اختيارات، أمثال، قرآن",
            type = SectionType.INDIVIDUAL,
            sortOrder = 2,
            isEnabled = true,
            participationMode = SectionParticipationMode.INDIVIDUAL,
            correctPoints = ScoringRules.S2_CORRECT_TEAM,
            wrongPenalty = ScoringRules.S2_WRONG_TEAM,
            guideText = "يختار كل متسابق رقماً من 1 إلى 14 ويجيب عن 4 أسئلة متتالية: (1) حرف بدون خصم (0)، (2) 3 اختيارات (-1)، (3) أمثال (-1)، (4) قرآن (-1). النتيجة الكاملة للمتسابق +4 أو -3، وللفريق من 7 أعضاء حتى 28 نقطة.",
            requirementsText = "56 سؤالاً للجلسة الكاملة (4 أسئلة × 14 متسابقاً) أو تسجيل شفهي سريع"
        ),
        Section(
            id = 3,
            name = "فقرة التخمين",
            description = "يطرح المدير سؤال تخمين ويحاول كل متسابق تخمين الإجابة (+1 فرد / +1 فريق)",
            type = SectionType.AXES,
            sortOrder = 3,
            isEnabled = true,
            participationMode = SectionParticipationMode.INDIVIDUAL,
            correctPoints = ScoringRules.S3_INDIVIDUAL_CORRECT,
            wrongPenalty = ScoringRules.S3_INDIVIDUAL_WRONG,
            guideText = "يطرح مدير المسابقة سؤال تخمين لكل فريق، ويخمن كل فرد من المتسابقين الإجابة؛ من يُصب يحصل على +1 له و+1 لفريقه (ويمكن التبديل للوضع الجماعي +3 / نقل 3).",
            requirementsText = "سؤالا تخمين يومياً (سؤال لكل فريق أو مشترك)"
        ),
        Section(
            id = 4,
            name = "جماعية المحاور وتبادل الدور",
            description = "إسلاميات وتاريخ ومنوعات (سؤال 1 أو 2 مع 4 خيارات وتبادل الدور عند الخطأ)",
            type = SectionType.SPECIAL,
            sortOrder = 4,
            isEnabled = true,
            participationMode = SectionParticipationMode.COLLECTIVE,
            correctPoints = ScoringRules.S4_ROUND_CORRECT,
            wrongPenalty = ScoringRules.S4_ROUND_WRONG,
            guideText = "جولات جماعية في (إسلاميات، تاريخ، منوعات) يختار الفريق رقم 1 أو 2 من 4 اختيارات. إذا أخطأ الفريق يُخصم -1 ويتحول السؤال تلقائياً للفريق الآخر، وإذا أجاب ينال +1.",
            requirementsText = "أسئلة جماعية بأربعة خيارات في محاور: إسلاميات، تاريخ، منوعات"
        ),
        Section(
            id = 5,
            name = "صح أم خطأ (السرعة)",
            description = "5 أسئلة يومياً لمتسابق سرعة واحد من كل فريق تُكتب وتُحتسب بالصحيح",
            type = SectionType.TRUE_FALSE,
            sortOrder = 5,
            isEnabled = true,
            participationMode = SectionParticipationMode.HYBRID,
            correctPoints = ScoringRules.S5_CORRECT,
            wrongPenalty = ScoringRules.S5_WRONG,
            guideText = "تُطرح 5 عبارات يومياً بسرعة على ممثل واحد لكل فريق (متسابق السرعة) ويكتب الإجابات (صح/خطأ)، ويُمنح الفريق +1 لكل إجابة صحيحة دون خصم.",
            requirementsText = "5 عبارات صح/خطأ يومياً + تحديد متسابق السرعة من كل فريق + ورقة وقلم"
        ),
        Section(
            id = 6,
            name = "فقرة الترتيب",
            description = "10 عناصر مخربطة متساوية للفريقين على الورقة (+5 للأصح و+1 أسبقية للورقة الأولى)",
            type = SectionType.ORDERING,
            sortOrder = 6,
            isEnabled = true,
            participationMode = SectionParticipationMode.COLLECTIVE,
            correctPoints = ScoringRules.S6_FIRST_CORRECT_TEAM,
            wrongPenalty = 0,
            guideText = "تُدخل 10 أسئلة/عناصر مخربطة متساوية للفريقين وتُكتب على الورقة؛ ينال كل فريق نقاطاً بقدر إجاباته الصحيحة، ومن يُجيب الكل صح ويُسلّم أولاً ينال 5 + 1 = 6 نقاط.",
            requirementsText = "10 عناصر/أسئلة للترتيب يومياً + أوراق كتابة للفريقين"
        ),
        Section(
            id = 7,
            name = "السؤال المشترك",
            description = "سؤال مشترك للفريقين يُكتب على الورقة وتُحتسب النقاط حسب صعوبته",
            type = SectionType.SPEED,
            sortOrder = 7,
            isEnabled = true,
            participationMode = SectionParticipationMode.COLLECTIVE,
            correctPoints = ScoringRules.S7_CORRECT,
            wrongPenalty = ScoringRules.S7_WRONG,
            guideText = "سؤال مشترك يُطرح على الفريقين معاً وتُكتب الإجابة على الورقة، ويُقيّم كل فريق حسب صحة الإجابة ودرجة صعوبة السؤال (مع إمكانية احتساب أفضلية السرعة).",
            requirementsText = "سؤال مشترك يومياً + أوراق كتابة للفريقين"
        ),
        Section(
            id = 8,
            name = "السؤال الجماعي القرآني",
            description = "يصف المدير موضوعاً أو كلمات ويستدل الفريق بالآية القرآنية الدالة عليها",
            type = SectionType.QURAN_COLLECTIVE,
            sortOrder = 8,
            isEnabled = true,
            participationMode = SectionParticipationMode.COLLECTIVE,
            correctPoints = 4,
            wrongPenalty = -1,
            guideText = "يذكر مدير المسابقة موضوعاً أو كلمات مفتاحية، وعلى كل فريق إحضار الآية القرآنية الدالة عليه مع التحقق من صحة التلاوة والاستدلال.",
            requirementsText = "سؤال قرآني استدلالي يومياً (الموضوع + السورة والآية المرجعية)"
        ),
        Section(
            id = 9,
            name = "السؤال الختامي المفتوح",
            description = "موضوع ختامي يطرحه المدير وتُمنح النقاط حسب جودة الإجابة وشمولها",
            type = SectionType.FINAL,
            sortOrder = 9,
            isEnabled = true,
            participationMode = SectionParticipationMode.COLLECTIVE,
            correctPoints = ScoringRules.S9_CORRECT,
            wrongPenalty = ScoringRules.S9_WRONG,
            guideText = "يطرح مدير المسابقة موضوعاً ختامياً مفتوحاً، ويقدم كل فريق إجابته وتُحتسب النقاط وفق جدول التقييم والمعايير المعتمدة.",
            requirementsText = "موضوع ختامي مفتوح وعناصر التقييم المرجعية"
        )
    )

    fun byId(id: Int): Section = defaultSections.firstOrNull { it.id == id } ?: defaultSections.first()
}
