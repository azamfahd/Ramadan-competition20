package com.example.data.io

import com.example.domain.model.QuestionCategories
import com.example.domain.model.QuestionImport
import com.example.domain.model.QuestionType

/**
 * محلل CSV متوافق مع RFC 4180 ويدعم الأعمدة الذكية الإضافية (الاختيارات، السورة، الحرف، التصنيف، اليوم).
 */
class CsvQuestionParser : QuestionParser {

    override val supportedExtensions: List<String> = listOf("csv")

    override fun parse(content: String): ParseResult = parseWithOptions(content, smartClassify = true)

    fun parseWithOptions(content: String, smartClassify: Boolean = true): ParseResult {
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
        val idxSection = headers.indexOfFirst { it == "section_id" || it == "section" || it == "الفقرة" }
        val idxAxis = headers.indexOfFirst { it == "axis" || it == "المحور" }
        val idxText = headers.indexOfFirst { it == "text" || it == "question" || it == "السؤال" }
        val idxAnswer = headers.indexOfFirst {
            it == "correct_answer" || it == "correctanswer" || it == "answer" || it == "الإجابة" || it == "الاجابة"
        }
        val idxDifficulty = headers.indexOfFirst { it == "difficulty" || it == "الصعوبة" }
        val idxPoints = headers.indexOfFirst { it == "points" || it == "النقاط" }
        val idxType = headers.indexOfFirst { it == "type" || it == "question_type" || it == "النوع" }
        val idxCategory = headers.indexOfFirst { it == "category" || it == "التصنيف" }
        val idxOpt1 = headers.indexOfFirst { it == "option1" || it == "opt1" || it == "اختيار1" }
        val idxOpt2 = headers.indexOfFirst { it == "option2" || it == "opt2" || it == "اختيار2" }
        val idxOpt3 = headers.indexOfFirst { it == "option3" || it == "opt3" || it == "اختيار3" }
        val idxOpt4 = headers.indexOfFirst { it == "option4" || it == "opt4" || it == "اختيار4" }
        val idxCorrectOpt = headers.indexOfFirst { it == "correct_option" || it == "correctoption" }
        val idxSurah = headers.indexOfFirst { it == "surah" || it == "surah_name" || it == "السورة" }
        val idxAyah = headers.indexOfFirst { it == "ayah" || it == "ayah_number" || it == "الآية" }
        val idxLetter = headers.indexOfFirst { it == "required_letter" || it == "letter" || it == "الحرف" }
        val idxDay = headers.indexOfFirst { it == "day_id" || it == "day" || it == "اليوم" }
        val idxExplanation = headers.indexOfFirst { it == "explanation" || it == "الشرح" }
        val idxRef = headers.indexOfFirst { it == "reference" || it == "source_reference" || it == "المصدر" }

        if (idxText == -1 || (idxAnswer == -1 && idxOpt1 == -1)) {
            return ParseResult(
                valid = emptyList(),
                errors = listOf(
                    ParseError(1, "الترويسة يجب أن تحتوي على: text, correct_answer (ويمكن إضافة section_id, option1..4, surah)")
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

                val sectionId = if (idxSection != -1) {
                    val sectionIdStr = col(idxSection)
                        ?: throw IllegalArgumentException("section_id مفقود")
                    val parsedSec = sectionIdStr.toIntOrNull()
                        ?: throw IllegalArgumentException("section_id ليس رقماً: $sectionIdStr")
                    if (parsedSec !in 1..9) {
                        throw IllegalArgumentException("section_id خارج النطاق 1..9: $parsedSec")
                    }
                    parsedSec
                } else {
                    0
                }

                val text = col(idxText)
                    ?: throw IllegalArgumentException("نص السؤال مفقود")
                val options = listOfNotNull(col(idxOpt1), col(idxOpt2), col(idxOpt3), col(idxOpt4))
                val correctOpt1Based = col(idxCorrectOpt)?.toIntOrNull()
                val answer = col(idxAnswer) ?: run {
                    if (correctOpt1Based != null && (correctOpt1Based - 1) in options.indices) {
                        options[correctOpt1Based - 1]
                    } else {
                        throw IllegalArgumentException("الإجابة الصحيحة مفقودة")
                    }
                }

                val difficulty = col(idxDifficulty)?.toIntOrNull() ?: 1
                val axisName = if (sectionId == 1) col(idxAxis) else null
                val explicitPoints = col(idxPoints)?.toIntOrNull()

                val base = QuestionImport(
                    sectionId = sectionId,
                    axisName = axisName,
                    text = text,
                    correctAnswer = answer,
                    difficulty = difficulty.coerceIn(1, 3),
                    points = (explicitPoints ?: defaultPointsFor(sectionId)).coerceAtLeast(1),
                    questionType = SmartQuestionClassifier.parseQuestionType(col(idxType)) ?: QuestionType.DIRECT,
                    category = col(idxCategory) ?: QuestionCategories.defaults.first(),
                    options = options,
                    correctOptionIndex = correctOpt1Based?.let { (it - 1).coerceIn(0, (options.size - 1).coerceAtLeast(0)) },
                    requiredLetter = col(idxLetter),
                    surahName = col(idxSurah),
                    ayahNumber = col(idxAyah),
                    explanation = col(idxExplanation),
                    sourceReference = col(idxRef),
                    targetDayId = col(idxDay)?.toIntOrNull()?.takeIf { it in 1..30 }
                )

                val enriched = SmartQuestionClassifier.enrich(
                    raw = base,
                    allowInferSection = (idxSection == -1),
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
        val lines = content.removePrefix("\uFEFF").lines().filter { it.isNotBlank() }
        if (lines.size < 2) return emptyList()

        val headers = parseCsvLine(lines[0]).map { it.trim().lowercase() }
        fun findCol(vararg aliases: String): Int =
            headers.indexOfFirst { h -> aliases.any { a -> h == a || h.contains(a) } }

        val idxSection = findCol("section_id", "section", "فقرة", "الفقرة")
        val idxAxis = findCol("axis_name", "axis", "محور", "المحور")
        val idxText = findCol("question_text", "question", "text", "سؤال", "السؤال")
        val idxAnswer = findCol("correct_answer", "answer", "إجابة", "الاجابة", "الإجابة", "الإجابة الصحيحة")
        val idxType = findCol("question_type", "type", "نوع", "النوع")
        val idxCategory = findCol("category", "تصنيف", "التصنيف", "موضوع")
        val idxOpt1 = findCol("option_1", "option1", "opt1", "خيار1", "خيار 1", "أ")
        val idxOpt2 = findCol("option_2", "option2", "opt2", "خيار2", "خيار 2", "ب")
        val idxOpt3 = findCol("option_3", "option3", "opt3", "خيار3", "خيار 3", "ج")
        val idxOpt4 = findCol("option_4", "option4", "opt4", "خيار4", "خيار 4", "د")
        val idxCorrectOpt = findCol("correct_option", "correct_index", "رقم الخيار")
        val idxLetter = findCol("required_letter", "letter", "حرف", "الحرف")
        val idxSurah = findCol("surah_name", "surah", "سورة", "السورة")
        val idxAyah = findCol("ayah_number", "ayah", "آية", "اية")
        val idxExplanation = findCol("explanation", "شرح", "توضيح")
        val idxRef = findCol("source_reference", "source", "مرجع", "المصدر")
        val idxDifficulty = findCol("difficulty", "صعوبة", "المستوى")
        val idxPoints = findCol("points", "نقاط", "النقاط")
        val idxDay = findCol("day", "day_id", "يوم", "اليوم")
        if (idxText == -1) return emptyList()

        val items = mutableListOf<com.example.domain.model.QuestionReviewItem>()
        for (i in 1 until lines.size) {
            val trimmed = lines[i].trim()
            if (trimmed.isEmpty()) continue
            val cols = parseCsvLine(trimmed)
            fun col(idx: Int): String? =
                if (idx in cols.indices) cols[idx].trim().takeIf { it.isNotEmpty() } else null
            val text = col(idxText).orEmpty()
            val options = listOfNotNull(col(idxOpt1), col(idxOpt2), col(idxOpt3), col(idxOpt4))
            val correctOpt1Based = col(idxCorrectOpt)?.toIntOrNull()
            val explicitAnswer = col(idxAnswer) ?: correctOpt1Based
                ?.takeIf { (it - 1) in options.indices }
                ?.let { options[it - 1] }
                .orEmpty()
            if (text.isBlank() && explicitAnswer.isBlank() && options.isEmpty()) continue

            val explicitSec = col(idxSection)?.toIntOrNull()?.takeIf { it in 1..9 }
            val explicitPoints = col(idxPoints)?.toIntOrNull()
            val base = QuestionImport(
                sectionId = explicitSec ?: 0,
                axisName = if (explicitSec == 1) col(idxAxis) else null,
                text = text,
                correctAnswer = explicitAnswer,
                difficulty = (col(idxDifficulty)?.toIntOrNull() ?: 1).coerceIn(1, 3),
                points = (explicitPoints ?: defaultPointsFor(explicitSec ?: 0)).coerceAtLeast(1),
                questionType = SmartQuestionClassifier.parseQuestionType(col(idxType)) ?: QuestionType.DIRECT,
                category = col(idxCategory) ?: QuestionCategories.defaults.first(),
                options = options,
                correctOptionIndex = correctOpt1Based?.let { it - 1 }?.takeIf { it in options.indices },
                requiredLetter = col(idxLetter),
                surahName = col(idxSurah),
                ayahNumber = col(idxAyah),
                explanation = col(idxExplanation),
                sourceReference = col(idxRef),
                targetDayId = col(idxDay)?.toIntOrNull()?.takeIf { it in 1..30 }
            )
            val enriched = SmartQuestionClassifier.enrich(
                raw = base,
                allowInferSection = (explicitSec == null),
                smartClassify = smartClassify
            ).let { q -> if (explicitPoints == null) q.copy(points = defaultPointsFor(q.sectionId)) else q }
            items += QuestionQualityAndDedupEngine.evaluateItem(
                raw = enriched,
                sourceLabel = "صف CSV ${i + 1}",
                sectionUncertainFlag = (explicitSec == null && enriched.questionType == QuestionType.DIRECT)
            )
        }
        return items
    }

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
