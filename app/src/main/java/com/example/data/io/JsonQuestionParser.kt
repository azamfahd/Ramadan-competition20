package com.example.data.io

import com.example.domain.model.QuestionCategories
import com.example.domain.model.QuestionImport
import com.example.domain.model.QuestionType
import org.json.JSONArray
import org.json.JSONObject

/**
 * محلل JSON يدعم الحقول الموسعة (options, type, category, surah, ayah, dayId) والتعرف الذكي.
 */
class JsonQuestionParser : QuestionParser {

    override val supportedExtensions: List<String> = listOf("json")

    override fun parse(content: String): ParseResult = parseWithOptions(content, smartClassify = true)

    fun parseWithOptions(content: String, smartClassify: Boolean = true): ParseResult {
        val valid = mutableListOf<ParsedQuestion>()
        val errors = mutableListOf<ParseError>()

        val root: Any = try {
            val trimmed = content.removePrefix("\uFEFF").trim()
            if (trimmed.startsWith("[")) JSONArray(trimmed) else JSONObject(trimmed)
        } catch (e: Exception) {
            return ParseResult(
                emptyList(),
                listOf(ParseError(0, "JSON غير صالح: ${e.message}"))
            )
        }

        val array = when (root) {
            is JSONArray -> root
            is JSONObject -> JSONArray().put(root)
            else -> return ParseResult(
                emptyList(),
                listOf(ParseError(0, "البنية الجذرية يجب أن تكون مصفوفة أو كائناً"))
            )
        }

        for (i in 0 until array.length()) {
            val rowNumber = i + 1
            try {
                val obj = array.getJSONObject(i)
                val hasSectionKey = hasAnyKey(obj, "sectionId", "section_id", "section")
                val sectionId = if (hasSectionKey) {
                    val s = getIntFlexible(obj, "sectionId", "section_id", "section")
                        ?: throw IllegalArgumentException("sectionId مفقود")
                    if (s !in 1..9) {
                        throw IllegalArgumentException("sectionId خارج النطاق 1..9: $s")
                    }
                    s
                } else {
                    0
                }

                val text = getStringFlexible(obj, "text", "question", "السؤال")
                    ?: throw IllegalArgumentException("text مفقود")
                val options = extractOptions(obj)
                val correctOptionIdx = getIntFlexible(obj, "correctOptionIndex", "correct_option_index", "correctOption", "correct_option")
                val correctAnswer = getStringFlexible(obj, "correctAnswer", "correct_answer", "answer", "الإجابة")
                    ?: if (correctOptionIdx != null && correctOptionIdx in options.indices) options[correctOptionIdx]
                    else throw IllegalArgumentException("correctAnswer مفقود")

                val difficulty = getIntFlexible(obj, "difficulty") ?: 1
                val explicitPoints = getIntFlexible(obj, "points")
                val axisName = if (sectionId == 1) getStringFlexible(obj, "axis", "axisName", "المحور") else null

                val base = QuestionImport(
                    sectionId = sectionId,
                    axisName = axisName,
                    text = text,
                    correctAnswer = correctAnswer,
                    difficulty = difficulty.coerceIn(1, 3),
                    points = (explicitPoints ?: defaultPointsFor(sectionId)).coerceAtLeast(1),
                    questionType = SmartQuestionClassifier.parseQuestionType(
                        getStringFlexible(obj, "questionType", "question_type", "type", "النوع")
                    ) ?: QuestionType.DIRECT,
                    category = getStringFlexible(obj, "category", "التصنيف") ?: QuestionCategories.defaults.first(),
                    options = options,
                    correctOptionIndex = correctOptionIdx?.takeIf { it in options.indices },
                    requiredLetter = getStringFlexible(obj, "requiredLetter", "required_letter", "letter", "الحرف"),
                    surahName = getStringFlexible(obj, "surahName", "surah_name", "surah", "السورة"),
                    ayahNumber = getStringFlexible(obj, "ayahNumber", "ayah_number", "ayah", "الآية"),
                    explanation = getStringFlexible(obj, "explanation", "الشرح"),
                    sourceReference = getStringFlexible(obj, "sourceReference", "source_reference", "reference", "المصدر"),
                    targetDayId = getIntFlexible(obj, "dayId", "day_id", "day", "اليوم")?.takeIf { it in 1..30 }
                )

                val enriched = SmartQuestionClassifier.enrich(
                    raw = base,
                    allowInferSection = !hasSectionKey,
                    smartClassify = smartClassify
                ).let { q ->
                    if (explicitPoints == null) q.copy(points = defaultPointsFor(q.sectionId)) else q
                }

                valid += ParsedQuestion(rowNumber = rowNumber, data = enriched)
            } catch (e: Exception) {
                errors += ParseError(rowNumber, e.message ?: "خطأ غير معروف")
            }
        }
        return ParseResult(valid, errors)
    }

    fun parseForReview(
        content: String,
        smartClassify: Boolean = true
    ): List<com.example.domain.model.QuestionReviewItem> {
        val trimmed = content.removePrefix("\uFEFF").trim()
        val array = when {
            trimmed.startsWith("[") -> JSONArray(trimmed)
            trimmed.startsWith("{") -> JSONArray().put(JSONObject(trimmed))
            else -> throw IllegalArgumentException("بنية ملف JSON غير صالحة")
        }
        val items = mutableListOf<com.example.domain.model.QuestionReviewItem>()
        for (i in 0 until array.length()) {
            val obj = array.optJSONObject(i) ?: continue
            val explicitSec = getIntFlexible(obj, "sectionId", "section_id", "section")?.takeIf { it in 1..9 }
            val text = getStringFlexible(obj, "text", "question", "السؤال").orEmpty()
            val options = extractOptions(obj)
            val correctOptionIdx = getIntFlexible(
                obj, "correctOptionIndex", "correct_option_index", "correctOption", "correct_option"
            )?.takeIf { it in options.indices }
            val answer = getStringFlexible(obj, "correctAnswer", "correct_answer", "answer", "الإجابة")
                ?: correctOptionIdx?.let { options[it] }
                .orEmpty()
            val explicitPoints = getIntFlexible(obj, "points")
            val base = QuestionImport(
                sectionId = explicitSec ?: 0,
                axisName = if (explicitSec == 1) getStringFlexible(obj, "axis", "axisName", "المحور") else null,
                text = text,
                correctAnswer = answer,
                difficulty = (getIntFlexible(obj, "difficulty") ?: 1).coerceIn(1, 3),
                points = (explicitPoints ?: defaultPointsFor(explicitSec ?: 0)).coerceAtLeast(1),
                questionType = SmartQuestionClassifier.parseQuestionType(
                    getStringFlexible(obj, "questionType", "question_type", "type", "النوع")
                ) ?: QuestionType.DIRECT,
                category = getStringFlexible(obj, "category", "التصنيف") ?: QuestionCategories.defaults.first(),
                options = options,
                correctOptionIndex = correctOptionIdx,
                requiredLetter = getStringFlexible(obj, "requiredLetter", "required_letter", "letter", "الحرف"),
                surahName = getStringFlexible(obj, "surahName", "surah_name", "surah", "السورة"),
                ayahNumber = getStringFlexible(obj, "ayahNumber", "ayah_number", "ayah", "الآية"),
                explanation = getStringFlexible(obj, "explanation", "الشرح"),
                sourceReference = getStringFlexible(obj, "sourceReference", "source_reference", "reference", "المصدر"),
                targetDayId = getIntFlexible(obj, "dayId", "day_id", "day", "اليوم")?.takeIf { it in 1..30 }
            )
            val enriched = SmartQuestionClassifier.enrich(
                raw = base,
                allowInferSection = (explicitSec == null),
                smartClassify = smartClassify
            ).let { q -> if (explicitPoints == null) q.copy(points = defaultPointsFor(q.sectionId)) else q }
            items += QuestionQualityAndDedupEngine.evaluateItem(
                raw = enriched,
                sourceLabel = "عنصر JSON ${i + 1}",
                sectionUncertainFlag = (explicitSec == null && enriched.questionType == QuestionType.DIRECT)
            )
        }
        return items
    }

    private fun extractOptions(obj: JSONObject): List<String> {
        val arrKey = obj.keys().asSequence().firstOrNull { it.equals("options", ignoreCase = true) }
        if (arrKey != null) {
            val arr = obj.optJSONArray(arrKey)
            if (arr != null) {
                val list = mutableListOf<String>()
                for (j in 0 until arr.length()) {
                    val v = arr.optString(j, "").trim()
                    if (v.isNotEmpty()) list += v
                }
                if (list.isNotEmpty()) return list.take(4)
            }
        }
        return listOfNotNull(
            getStringFlexible(obj, "option1", "opt1"),
            getStringFlexible(obj, "option2", "opt2"),
            getStringFlexible(obj, "option3", "opt3"),
            getStringFlexible(obj, "option4", "opt4")
        )
    }

    private fun hasAnyKey(obj: JSONObject, vararg keys: String): Boolean =
        keys.any { k -> obj.keys().asSequence().any { it.equals(k, ignoreCase = true) } }

    private fun defaultPointsFor(sectionId: Int): Int = when (sectionId) {
        1 -> 2
        2 -> 1
        3 -> 3
        4 -> 5
        5 -> 1
        6 -> 5
        7 -> 2
        8 -> 3
        9 -> 10
        else -> 1
    }

    private fun getStringFlexible(obj: JSONObject, vararg keys: String): String? {
        for (k in keys) {
            val matchedKey = obj.keys().asSequence().firstOrNull { it.equals(k, ignoreCase = true) } ?: continue
            if (!obj.isNull(matchedKey)) {
                val v = obj.optString(matchedKey, "")
                if (v.isNotBlank()) return v.trim()
            }
        }
        return null
    }

    private fun getIntFlexible(obj: JSONObject, vararg keys: String): Int? {
        for (k in keys) {
            val matchedKey = obj.keys().asSequence().firstOrNull { it.equals(k, ignoreCase = true) } ?: continue
            if (!obj.isNull(matchedKey)) {
                return try {
                    obj.getInt(matchedKey)
                } catch (_: Exception) {
                    obj.optString(matchedKey).toIntOrNull()
                }
            }
        }
        return null
    }
}
