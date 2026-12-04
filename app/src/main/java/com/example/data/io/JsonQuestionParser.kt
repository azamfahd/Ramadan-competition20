package com.example.data.io

import com.example.domain.model.QuestionImport
import org.json.JSONArray
import org.json.JSONObject

/**
 * محلل JSON يقبل مصفوفة من الكائنات أو كائناً مفرداً.
 */
class JsonQuestionParser : QuestionParser {

    override val supportedExtensions: List<String> = listOf("json")

    override fun parse(content: String): ParseResult {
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
                val sectionId = getIntFlexible(obj, "sectionId", "section_id", "section")
                    ?: throw IllegalArgumentException("sectionId مفقود")
                if (sectionId !in 1..9) {
                    throw IllegalArgumentException("sectionId خارج النطاق 1..9: $sectionId")
                }

                val text = getStringFlexible(obj, "text", "question", "السؤال")
                    ?: throw IllegalArgumentException("text مفقود")
                val correctAnswer = getStringFlexible(obj, "correctAnswer", "correct_answer", "answer", "الإجابة")
                    ?: throw IllegalArgumentException("correctAnswer مفقود")

                val difficulty = getIntFlexible(obj, "difficulty") ?: 1
                val points = getIntFlexible(obj, "points") ?: defaultPointsFor(sectionId)
                val axisName = if (sectionId == 1) getStringFlexible(obj, "axis", "axisName", "المحور") else null

                valid += ParsedQuestion(
                    rowNumber = rowNumber,
                    data = QuestionImport(
                        sectionId = sectionId,
                        axisName = axisName,
                        text = text,
                        correctAnswer = correctAnswer,
                        difficulty = difficulty.coerceIn(1, 3),
                        points = points.coerceAtLeast(1)
                    )
                )
            } catch (e: Exception) {
                errors += ParseError(rowNumber, e.message ?: "خطأ غير معروف")
            }
        }
        return ParseResult(valid, errors)
    }

    private fun defaultPointsFor(sectionId: Int): Int = when (sectionId) {
        1 -> 2
        2 -> 1
        3 -> 3
        4 -> 5
        5 -> 1
        6 -> 5
        7 -> 2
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
