package com.example.domain.model

/**
 * Engine strategy for smart question import.
 */
enum class ImportEngineMode(
    val labelAr: String,
    val subtitleAr: String
) {
    LOCAL_FAST(
        labelAr = "محلي سريع (بدون إنترنت)",
        subtitleAr = "مجاني وفوري لملفات Excel وCSV وJSON والنصوص شبه المنظمة."
    ),
    HYBRID_SMART(
        labelAr = "هجين ذكي (موصى به)",
        subtitleAr = "يحلّل الملفات النصية محلياً أولاً، ويستخدم Gemini للصور والخط اليدوي وPDF وإصلاح النواقص."
    ),
    GEMINI_FULL(
        labelAr = "تحليل كامل بـ Gemini",
        subtitleAr = "يرسل النص أو الملفات بالكامل إلى الذكاء الاصطناعي لتفكيك النصوص الفوضوية بدقة قصوى."
    )
}

enum class ReviewItemStatus(val labelAr: String) {
    READY("جاهز للحفظ"),
    NEEDS_REVIEW("ناقص / يحتاج مراجعة"),
    DUPLICATE("مكرر / متشابه"),
    SKIPPED("متجاهَل")
}

enum class ReviewOriginEngine(val labelAr: String) {
    LOCAL("محلي"),
    GEMINI("Gemini"),
    HYBRID_REPAIRED("إصلاح بالذكاء")
}

enum class ImportIssueSeverity {
    CRITICAL,
    WARNING,
    INFO
}

enum class ImportIssueType(
    val labelAr: String,
    val hintAr: String,
    val severity: ImportIssueSeverity
) {
    MISSING_QUESTION_TEXT(
        "نص السؤال مفقود",
        "اكتب نص السؤال أو احذف هذا العنصر.",
        ImportIssueSeverity.CRITICAL
    ),
    MISSING_ANSWER(
        "الإجابة مفقودة",
        "أدخل الإجابة الصحيحة أو استخدم اقتراح الذكاء لإكمالها.",
        ImportIssueSeverity.CRITICAL
    ),
    AMBIGUOUS_OPTION(
        "إجابة الاختيارات غير محددة",
        "اضغط على أحد الخيارات لتحديد الإجابة الصحيحة.",
        ImportIssueSeverity.CRITICAL
    ),
    TOO_FEW_OPTIONS(
        "خيارات غير مكتملة",
        "سؤال الاختيارات يحتاج خيارين على الأقل.",
        ImportIssueSeverity.WARNING
    ),
    MISSING_SURAH_OR_AYAH(
        "بيانات قرآنية ناقصة",
        "يُفضّل تحديد اسم السورة أو رقم الآية لهذا السؤال.",
        ImportIssueSeverity.WARNING
    ),
    MISSING_REQUIRED_LETTER(
        "الحرف المطلوب مفقود",
        "حدد الحرف الذي يجب أن تبدأ به الإجابة.",
        ImportIssueSeverity.WARNING
    ),
    SECTION_UNCERTAIN(
        "الفقرة غير مؤكدة",
        "تحقق من رقم الفقرة (1–9) أو اخترها يدوياً.",
        ImportIssueSeverity.INFO
    ),
    LOW_OCR_CONFIDENCE(
        "قراءة غير واضحة",
        "يُحتمل وجود خطأ قراءة من الصورة أو الخط اليدوي؛ راجع النص.",
        ImportIssueSeverity.WARNING
    ),
    MULTI_QUESTION_MERGED(
        "احتمال دمج سؤالين",
        "يمكنك تقسيمه تلقائياً إلى سؤالين منفصلين.",
        ImportIssueSeverity.WARNING
    ),
    EXACT_DUPLICATE(
        "مكرر تماماً",
        "هذا السؤال موجود بنفس النص تقريباً.",
        ImportIssueSeverity.CRITICAL
    ),
    NEAR_DUPLICATE(
        "مشابه لسؤال آخر",
        "قارن النصين ثم اختر التخطي أو الإبقاء.",
        ImportIssueSeverity.WARNING
    )
}

enum class ReviewFilterTab(val labelAr: String) {
    ALL("الكل"),
    READY("جاهز"),
    NEEDS_REVIEW("ناقص"),
    DUPLICATE("مكرر"),
    HAS_SUGGESTION("اقتراح ذكاء"),
    SKIPPED("متجاهَل")
}

data class DuplicateMatchInfo(
    val matchedQuestionText: String,
    val similarityPercent: Int,
    val fromCurrentBatch: Boolean
)

data class QuestionSuggestedPatch(
    val text: String? = null,
    val correctAnswer: String? = null,
    val options: List<String>? = null,
    val correctOptionIndex: Int? = null,
    val questionType: QuestionType? = null,
    val sectionId: Int? = null,
    val category: String? = null,
    val surahName: String? = null,
    val ayahNumber: String? = null,
    val requiredLetter: String? = null,
    val splitCandidates: List<Pair<String, String>>? = null,
    val confidence: Int = 75,
    val reasonAr: String = ""
)

data class QuestionReviewItem(
    val id: String,
    val data: QuestionImport,
    val sourceLabel: String = "",
    val originEngine: ReviewOriginEngine = ReviewOriginEngine.LOCAL,
    val confidence: Int = 85,
    val status: ReviewItemStatus = ReviewItemStatus.READY,
    val issues: List<ImportIssueType> = emptyList(),
    val duplicateMatch: DuplicateMatchInfo? = null,
    val suggestedPatch: QuestionSuggestedPatch? = null,
    val isManuallyKeptDuplicate: Boolean = false,
    val isUserSkipped: Boolean = false,
    val lowOcrFlag: Boolean = false,
    val sectionUncertainFlag: Boolean = false
) {
    val hasCriticalIssue: Boolean
        get() = issues.any { it.severity == ImportIssueSeverity.CRITICAL }

    val canSaveDirectly: Boolean
        get() = status == ReviewItemStatus.READY ||
            (isManuallyKeptDuplicate && !isUserSkipped && issues.none {
                it == ImportIssueType.MISSING_QUESTION_TEXT ||
                    it == ImportIssueType.MISSING_ANSWER ||
                    it == ImportIssueType.AMBIGUOUS_OPTION
            })
}

data class FailedImportUnit(
    val label: String,
    val reason: String,
    val kind: String = "PAGE",
    val pageNumber: Int? = null,
    val uriString: String? = null,
    val rawTextChunk: String? = null
)

data class BatchProgress(
    val sourceName: String = "",
    val totalUnits: Int = 0,
    val processedUnits: Int = 0,
    val extractedCount: Int = 0,
    val failedUnits: Int = 0,
    val isPaused: Boolean = false,
    val statusMessage: String = ""
) {
    val fraction: Float
        get() = if (totalUnits <= 0) 0f else (processedUnits.toFloat() / totalUnits.toFloat()).coerceIn(0f, 1f)
}

data class ImportDraftSession(
    val draftId: String,
    val sourceName: String,
    val savedAtMillis: Long,
    val items: List<QuestionReviewItem>,
    val failedUnits: List<FailedImportUnit> = emptyList()
)

data class SavedDraftSummary(
    val sourceName: String,
    val savedAtMillis: Long,
    val totalCount: Int,
    val readyCount: Int,
    val needsReviewCount: Int
)

data class SectionOptionInfo(
    val id: Int,
    val name: String,
    val description: String = ""
) {
    companion object {
        val defaults: List<SectionOptionInfo> = listOf(
            SectionOptionInfo(1, "أسئلة متنوعة / محور اليوم", "سؤال مباشر أو خيارات عامة"),
            SectionOptionInfo(2, "تحدي الحرف", "سؤال تبدأ إجابته بحرف محدد"),
            SectionOptionInfo(3, "التخمين والاستنتاج", "من القائل أو خمّن الإجابة"),
            SectionOptionInfo(4, "الاختيارات المتعددة", "سؤال بخيارات متعددة (3–4 خيارات)"),
            SectionOptionInfo(5, "صح أم خطأ", "عبارة يُجاب عنها بصح أو خطأ"),
            SectionOptionInfo(6, "الترتيب والتسلسل", "ترتيب زمني أو منطقي لعناصر"),
            SectionOptionInfo(7, "السؤال المشترك والسرعة", "سؤال مشترك للفريقين"),
            SectionOptionInfo(8, "الفقرة القرآنية", "آية وسورة من القرآن الكريم"),
            SectionOptionInfo(9, "الفقرة الختامية المفتوحة", "سؤال تحليلي واسع مفتوح")
        )
    }
}
