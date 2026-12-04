package com.example.data.io

import com.example.domain.model.QuestionImport

/**
 * محلل CSV متوافق مع RFC 4180 (يدعم الاقتباس واستخدام الفواصل داخله).
 * الأعمدة المطلوبة:
 *   section_id, axis, text, correct_answer, [difficulty], [points]
 */
class CsvQuestionParser : QuestionParser {

    override val supportedExtensions: List<String> = listOf("csv")

    override fun parse(content: String): ParseResult {
        val valid = mutableListOf<ParsedQuestion>()
        val errors = mutableListOf<ParseError>()

        val cleanContent = content.removePrefix("\uFEFF")
        val lines = cleanContent.lines()
        if (lines.size < 2) {
            return ParseResult(
                valid = emptyList(),
                errors = listOf(ParseError(0, "الملف فارغ أو يحتوي على ترويسة فقط"))
            )
        }

        val headers = parseCsvLine(lines[0]).map { it.trim().lowercase() }
        val idxSection = headers.indexOfFirst { it == "section_id" || it == "section" }
        val idxAxis = headers.indexOfFirst { it == "axis" || it == "المحور" }
        val idxText = headers.indexOfFirst { it == "text" || it == "question" || it == "السؤال" }
        val idxAnswer = headers.indexOfFirst {
            it == "correct_answer" || it == "correctanswer" || it == "answer" || it == "الإجابة"
        }
        val idxDifficulty = headers.indexOfFirst { it == "difficulty" || it == "الصعوبة" }
        val idxPoints = headers.indexOfFirst { it == "points" || it == "النقاط" }

        if (idxSection == -1 || idxText == -1 || idxAnswer == -1) {
            return ParseResult(
                valid = emptyList(),
                errors = listOf(
                    ParseError(1, "الترويسة يجب أن تحتوي على: section_id, text, correct_answer")
                )
            )
        }

        lines.drop(1).forEachIndexed { i, raw ->
            val rowNumber = i + 2
            val trimmed = raw.trim()
            if (trimmed.isEmpty()) return@forEachIndexed

            try {
                val cols = parseCsvLine(trimmed)
                fun col(idx: Int): String? =
                    if (idx in cols.indices) cols[idx].trim().ifEmpty { null } else null

                val sectionIdStr = col(idxSection)
                    ?: throw IllegalArgumentException("section_id مفقود")
                val sectionId = sectionIdStr.toIntOrNull()
                    ?: throw IllegalArgumentException("section_id ليس رقماً: $sectionIdStr")
                if (sectionId !in 1..9) {
                    throw IllegalArgumentException("section_id خارج النطاق 1..9: $sectionId")
                }

                val text = col(idxText)
                    ?: throw IllegalArgumentException("نص السؤال مفقود")
                val answer = col(idxAnswer)
                    ?: throw IllegalArgumentException("الإجابة الصحيحة مفقودة")

                val difficulty = col(idxDifficulty)?.toIntOrNull() ?: 1
                val points = col(idxPoints)?.toIntOrNull() ?: defaultPointsFor(sectionId)
                val axisName = if (sectionId == 1) col(idxAxis) else null

                valid += ParsedQuestion(
                    rowNumber = rowNumber,
                    data = QuestionImport(
                        sectionId = sectionId,
                        axisName = axisName,
                        text = text,
                        correctAnswer = answer,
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

    private fun parseCsvLine(line: String): List<String> {
        val result = mutableListOf<String>()
        val current = StringBuilder()
        var inQuotes = false
        var i = 0
        while (i < line.length) {
            val c = line[i]
            when {
                c == '"' && !inQuotes -> inQuotes = true
                c == '"' && inQuotes && i + 1 < line.length && line[i + 1] == '"' -> {
                    current.append('"')
                    i++
                }
                c == '"' && inQuotes -> inQuotes = false
                c == ',' && !inQuotes -> {
                    result += current.toString()
                    current.clear()
                }
                else -> current.append(c)
            }
            i++
        }
        result += current.toString()
        return result
    }
}
