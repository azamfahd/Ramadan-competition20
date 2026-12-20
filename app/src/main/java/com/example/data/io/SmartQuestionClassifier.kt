package com.example.data.io

import com.example.domain.model.QuestionCategories
import com.example.domain.model.QuestionImport
import com.example.domain.model.QuestionType

object SmartQuestionClassifier {

    private val surahRegex = Regex("""سورة\s+([\p{IsArabic}]{2,20})""")
    private val ayahRegex = Regex("""(?:آية|اية|رقم)\s*:?\s*(\d{1,3})""")
    private val letterRegex = Regex("""(?:يبدأ بحرف|بحرف)\s+([\p{IsArabic}])""")
    private val inlineOptionRegex = Regex("""(?:^|\n)\s*(?:[أابجدهـ]|[1-4]|[A-Da-d])\s*[).:\-]\s*(.+)""")

    fun enrich(
        raw: QuestionImport,
        allowInferSection: Boolean = true,
        smartClassify: Boolean = true
    ): QuestionImport {
        if (!smartClassify) return raw

        val extractedOptions = if (raw.options.isEmpty()) extractInlineOptions(raw.text) else raw.options
        val cleanText = if (raw.options.isEmpty() && extractedOptions.isNotEmpty()) {
            stripInlineOptionsFromText(raw.text)
        } else {
            raw.text.trim()
        }

        val detectedSurah = raw.surahName?.takeIf { it.isNotBlank() }
            ?: surahRegex.find(cleanText)?.groupValues?.getOrNull(1)
            ?: surahRegex.find(raw.correctAnswer)?.groupValues?.getOrNull(1)

        val detectedAyah = raw.ayahNumber?.takeIf { it.isNotBlank() }
            ?: ayahRegex.find(cleanText)?.groupValues?.getOrNull(1)
            ?: ayahRegex.find(raw.correctAnswer)?.groupValues?.getOrNull(1)

        val detectedLetter = raw.requiredLetter?.takeIf { it.isNotBlank() }
            ?: letterRegex.find(cleanText)?.groupValues?.getOrNull(1)

        val detectedType = detectType(
            explicit = raw.questionType,
            text = cleanText,
            answer = raw.correctAnswer,
            options = extractedOptions,
            surahName = detectedSurah,
            requiredLetter = detectedLetter
        )

        val detectedCorrectIdx = when {
            raw.correctOptionIndex != null && raw.correctOptionIndex in extractedOptions.indices -> raw.correctOptionIndex
            extractedOptions.isNotEmpty() -> {
                val ansTrim = raw.correctAnswer.trim()
                if (ansTrim.isBlank()) {
                    null
                } else {
                    val matchIdx = extractedOptions.indexOfFirst {
                        it.equals(ansTrim, ignoreCase = true) ||
                            (ansTrim.length >= 2 && (it.contains(ansTrim) || ansTrim.contains(it)))
                    }
                    if (matchIdx >= 0) matchIdx else null
                }
            }
            detectedType == QuestionType.TRUE_FALSE -> when (raw.correctAnswer.trim()) {
                "صح", "صواب", "صحيح" -> 0
                "خطأ", "خطا" -> 1
                else -> null
            }
            else -> null
        }

        val detectedCategory = if (raw.category != QuestionCategories.defaults.first() && raw.category.isNotBlank()) {
            raw.category
        } else {
            detectCategory("$cleanText ${raw.correctAnswer} ${detectedSurah.orEmpty()}")
        }

        val resolvedSection = if (allowInferSection && raw.sectionId !in 1..9) {
            inferSection(detectedType, detectedCategory)
        } else {
            raw.sectionId.coerceIn(1, 9)
        }

        return raw.copy(
            sectionId = resolvedSection,
            text = cleanText,
            questionType = detectedType,
            category = detectedCategory,
            options = if (detectedType == QuestionType.TRUE_FALSE && extractedOptions.isEmpty()) {
                listOf("صح", "خطأ")
            } else {
                extractedOptions
            },
            correctOptionIndex = detectedCorrectIdx,
            surahName = detectedSurah,
            ayahNumber = detectedAyah,
            requiredLetter = detectedLetter
        )
    }

    fun detectType(
        explicit: QuestionType,
        text: String,
        answer: String,
        options: List<String>,
        surahName: String?,
        requiredLetter: String?
    ): QuestionType {
        if (explicit != QuestionType.DIRECT) return explicit
        if (options.size >= 2) return QuestionType.MCQ
        val ans = answer.trim()
        val combined = "$text $ans"
        return when {
            ans == "صح" || ans == "خطأ" || combined.contains("صح أم خطأ") || combined.contains("صح ام خطأ") ->
                QuestionType.TRUE_FALSE
            !surahName.isNullOrBlank() || combined.contains("آية") || combined.contains("السورة") ||
                combined.contains("اقرأ قوله") || combined.contains("أكمل قول") ->
                QuestionType.QURAN
            !requiredLetter.isNullOrBlank() || combined.contains("بحرف") ->
                QuestionType.LETTER
            combined.contains("رتب") || combined.contains("ترتيب") || combined.contains("تصاعدياً") || combined.contains("زمنياً") ->
                QuestionType.ORDERING
            combined.contains("خمّن") || combined.contains("خمن") || combined.contains("من القائل") || combined.contains("من أكون") ->
                QuestionType.GUESSING
            combined.contains("ناقش") || combined.contains("اشرح") || combined.contains("اذكر أهم") ->
                QuestionType.OPEN
            else -> QuestionType.DIRECT
        }
    }

    fun detectCategory(combinedText: String): String = when {
        combinedText.containsAny("سورة", "آية", "القرآن", "تفسير", "التنزيل", "مكية", "مدنية") -> "قرآن وتفسير"
        combinedText.containsAny("حديث", "صلى الله عليه", "رواه", "البخاري", "مسلم", "أخلاق", "الصدق", "الأمانة") -> "حديث وأخلاق"
        combinedText.containsAny("صلاة", "زكاة", "صوم", "رمضان", "حج", "وضوء", "طهارة", "ركعة", "فقه") -> "فقه وعبادات"
        combinedText.containsAny("غزوة", "الصحابة", "خليفة", "الرسول", "النبي", "الهجرة", "السيرة", "تاريخ") -> "سيرة وتاريخ"
        combinedText.containsAny("أركان الإيمان", "التوحيد", "الملائكة", "القدر", "عقيدة") -> "عقيدة"
        combinedText.containsAny("شاعر", "بلاغة", "نحو", "إعراب", "مرادف", "معنى كلمة", "أدب") -> "لغة وأدب"
        combinedText.containsAny("كوكب", "عاصمة", "قارة", "مكتشف", "عنصر", "كم عدد", "رياضي") -> "علوم وجغرافيا"
        else -> "ثقافة عامة"
    }

    fun inferSection(type: QuestionType, category: String): Int = when (type) {
        QuestionType.QURAN -> 8
        QuestionType.TRUE_FALSE -> 5
        QuestionType.ORDERING -> 6
        QuestionType.GUESSING -> 3
        QuestionType.OPEN -> 9
        QuestionType.SHARED -> 7
        QuestionType.LETTER -> 2
        QuestionType.MCQ -> if (category == "قرآن وتفسير") 1 else 4
        QuestionType.DIRECT -> 1
    }

    fun parseQuestionType(raw: String?): QuestionType? {
        val norm = raw?.trim()?.lowercase() ?: return null
        return when (norm) {
            "mcq", "choice", "multiple_choice", "اختيار من متعدد", "خيارات", "اختيارات" -> QuestionType.MCQ
            "true_false", "tf", "boolean", "صح وخطأ", "صح أم خطأ", "صواب وخطأ" -> QuestionType.TRUE_FALSE
            "quran", "quranic", "قرآني", "قراني", "الفقرة القرآنية", "آيات" -> QuestionType.QURAN
            "letter", "حرف", "تحدي الحرف" -> QuestionType.LETTER
            "ordering", "order", "ترتيب" -> QuestionType.ORDERING
            "guessing", "guess", "تخمين" -> QuestionType.GUESSING
            "open", "essay", "مفتوح", "ختامي" -> QuestionType.OPEN
            "shared", "speed", "مشترك", "سرعة" -> QuestionType.SHARED
            "direct", "مباشر" -> QuestionType.DIRECT
            else -> QuestionType.entries.firstOrNull { it.name.equals(norm, ignoreCase = true) }
        }
    }

    private fun extractInlineOptions(text: String): List<String> {
        val matches = inlineOptionRegex.findAll(text).map { it.groupValues[1].trim() }.filter { it.isNotEmpty() }.toList()
        return if (matches.size >= 2) matches.take(4) else emptyList()
    }

    private fun stripInlineOptionsFromText(text: String): String {
        val firstMatch = inlineOptionRegex.find(text) ?: return text.trim()
        return text.substring(0, firstMatch.range.first).trim()
    }

    private fun String.containsAny(vararg needles: String): Boolean =
        needles.any { this.contains(it, ignoreCase = true) }
}
