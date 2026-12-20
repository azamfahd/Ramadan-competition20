package com.example.data.io

import com.example.domain.model.QuestionImport

/**
 * Smart plain-text question parser supporting pasted blocks (`س:`/`ج:`, numbered blocks, inline options أ/ب/ج/د, or tab-separated Q&A).
 */
class SmartTextQuestionParser : QuestionParser {

    override val supportedExtensions: List<String> = listOf("txt")

    override fun parse(content: String): ParseResult = parseSmartText(content, smartClassify = true)

    fun parseSmartText(content: String, smartClassify: Boolean = true): ParseResult {
        val cleaned = content.removePrefix("\uFEFF").trim()
        if (cleaned.isEmpty()) {
            return ParseResult(emptyList(), listOf(ParseError(0, "النص فارغ")))
        }

        val valid = mutableListOf<ParsedQuestion>()
        val errors = mutableListOf<ParseError>()

        // Split by blank lines or question prefix lines ("س:" / "سؤال" / "1." / "1-")
        val rawLines = cleaned.lines()
        val blocks = mutableListOf<MutableList<String>>()
        val qStartRegex = Regex("""^(?:س\s*[:\-]|سؤال\s*\d*\s*[:\-]|\d+\s*[).\-]\s+)""")

        for (line in rawLines) {
            val trimmed = line.trim()
            if (trimmed.isEmpty()) {
                if (blocks.isNotEmpty() && blocks.last().isNotEmpty()) {
                    blocks.add(mutableListOf())
                }
                continue
            }
            if (qStartRegex.containsMatchIn(trimmed) && blocks.lastOrNull()?.any {
                    it.contains("ج:") || it.contains("الإجابة") || it.contains("الاجابة")
                } == true) {
                blocks.add(mutableListOf(trimmed))
            } else {
                if (blocks.isEmpty()) blocks.add(mutableListOf())
                blocks.last().add(trimmed)
            }
        }

        val nonEmptyBlocks = blocks.filter { it.isNotEmpty() }
        if (nonEmptyBlocks.size == 1 && nonEmptyBlocks[0].all { it.contains("\t") || it.contains("|") }) {
            // Line-by-line delimited format: Question \t Answer [\t Section]
            nonEmptyBlocks[0].forEachIndexed { idx, line ->
                val sep = if ('\t' in line) '\t' else '|'
                val parts = line.split(sep).map { it.trim() }
                if (parts.size < 2 || parts[0].isBlank() || parts[1].isBlank()) {
                    errors += ParseError(idx + 1, "صيغة السطر غير مكتملة")
                } else {
                    val explicitSec = parts.getOrNull(2)?.toIntOrNull()?.takeIf { it in 1..9 } ?: 0
                    val enriched = SmartQuestionClassifier.enrich(
                        raw = QuestionImport(
                            sectionId = explicitSec,
                            text = parts[0],
                            correctAnswer = parts[1],
                            points = defaultPointsFor(explicitSec)
                        ),
                        allowInferSection = (explicitSec == 0),
                        smartClassify = smartClassify
                    ).let { q -> q.copy(points = defaultPointsFor(q.sectionId)) }
                    valid += ParsedQuestion(idx + 1, enriched)
                }
            }
            return ParseResult(valid, errors)
        }

        nonEmptyBlocks.forEachIndexed { idx, block ->
            val rowNum = idx + 1
            try {
                val parsed = parseBlock(block, smartClassify)
                valid += ParsedQuestion(rowNum, parsed)
            } catch (e: Exception) {
                errors += ParseError(rowNum, e.message ?: "تعذر تحليل الفقرة")
            }
        }
        return ParseResult(valid, errors)
    }

    private fun parseBlock(lines: List<String>, smartClassify: Boolean): QuestionImport {
        val optionRegex = Regex("""^(?:[أابجدهـ]|[1-4]|[A-Da-d])\s*[).:\-]\s*(.+)$""")
        val answerPrefixRegex = Regex("""^(?:ج|جواب|الإجابة|الاجابة|الإجابة الصحيحة|answer)\s*[:\-]\s*(.+)$""", RegexOption.IGNORE_CASE)
        val sectionPrefixRegex = Regex("""^(?:فقرة|الفقرة|section)\s*[:\-]\s*(\d+)$""", RegexOption.IGNORE_CASE)
        val dayPrefixRegex = Regex("""^(?:يوم|اليوم|day)\s*[:\-]\s*(\d+)$""", RegexOption.IGNORE_CASE)
        val qPrefixRegex = Regex("""^(?:س\s*[:\-]\s*|سؤال\s*\d*\s*[:\-]\s*|\d+\s*[).\-]\s+)""")

        val questionLines = mutableListOf<String>()
        val options = mutableListOf<String>()
        var answer: String? = null
        var explicitSection: Int? = null
        var targetDayId: Int? = null

        for (line in lines) {
            val secMatch = sectionPrefixRegex.matchEntire(line)
            if (secMatch != null) {
                explicitSection = secMatch.groupValues[1].toIntOrNull()?.takeIf { it in 1..9 }
                continue
            }
            val dayMatch = dayPrefixRegex.matchEntire(line)
            if (dayMatch != null) {
                targetDayId = dayMatch.groupValues[1].toIntOrNull()?.takeIf { it in 1..30 }
                continue
            }
            val ansMatch = answerPrefixRegex.matchEntire(line)
            if (ansMatch != null) {
                answer = ansMatch.groupValues[1].trim()
                continue
            }
            val optMatch = optionRegex.matchEntire(line)
            if (optMatch != null && questionLines.isNotEmpty()) {
                options += optMatch.groupValues[1].trim()
                continue
            }
            val cleanedLine = if (questionLines.isEmpty()) line.replaceFirst(qPrefixRegex, "").trim() else line
            if (cleanedLine.isNotBlank()) questionLines += cleanedLine
        }

        val text = questionLines.joinToString(" ").trim()
        if (text.isBlank()) throw IllegalArgumentException("نص السؤال مفقود")

        val resolvedAnswer = answer?.takeIf { it.isNotBlank() }
            ?: if (options.isNotEmpty()) options.first()
            else throw IllegalArgumentException("الإجابة مفقودة (أضف سطراً يبدأ بـ ج:)")

        val sec = explicitSection ?: 0
        val enriched = SmartQuestionClassifier.enrich(
            raw = QuestionImport(
                sectionId = sec,
                text = text,
                correctAnswer = resolvedAnswer,
                options = options.take(4),
                targetDayId = targetDayId
            ),
            allowInferSection = (explicitSection == null),
            smartClassify = smartClassify
        )
        return enriched.copy(points = defaultPointsFor(enriched.sectionId))
    }

    /**
     * Review-safe parser: keeps incomplete questions (missing answer / unspecified MCQ answer)
     * instead of dropping them or silently guessing the first option.
     */
    fun parseForReview(
        content: String,
        smartClassify: Boolean = true,
        sourcePrefix: String = "سطر"
    ): List<com.example.domain.model.QuestionReviewItem> {
        val cleaned = content.removePrefix("\uFEFF").trim()
        if (cleaned.isEmpty()) return emptyList()

        val rawLines = cleaned.lines()
        val blocks = mutableListOf<MutableList<String>>()
        val qStartRegex = Regex("""^(?:س\s*[:\-]|سؤال\s*\d*\s*[:\-]|\d+\s*[).\-]\s+)""")
        val ansLineRegex = Regex("""^(?:ج|جواب|الإجابة|الاجابة|الإجابة الصحيحة|answer)\s*[:\-]""", RegexOption.IGNORE_CASE)

        // Check tab/pipe separated lines first
        val nonBlankLines = rawLines.map { it.trim() }.filter { it.isNotEmpty() }
        if (nonBlankLines.isNotEmpty() && nonBlankLines.all { it.contains("\t") || it.contains("|") }) {
            return nonBlankLines.mapIndexedNotNull { idx, line ->
                val sep = if ('\t' in line) '\t' else '|'
                val parts = line.split(sep).map { it.trim() }
                val qText = parts.getOrNull(0).orEmpty()
                val ansText = parts.getOrNull(1).orEmpty()
                if (qText.isBlank() && ansText.isBlank()) return@mapIndexedNotNull null
                val explicitSec = parts.getOrNull(2)?.toIntOrNull()?.takeIf { it in 1..9 }
                val enriched = SmartQuestionClassifier.enrich(
                    raw = QuestionImport(
                        sectionId = explicitSec ?: 0,
                        text = qText,
                        correctAnswer = ansText,
                        points = defaultPointsFor(explicitSec ?: 0)
                    ),
                    allowInferSection = (explicitSec == null),
                    smartClassify = smartClassify
                ).let { q -> q.copy(points = defaultPointsFor(q.sectionId)) }
                QuestionQualityAndDedupEngine.evaluateItem(
                    raw = enriched,
                    sourceLabel = "$sourcePrefix ${idx + 1}",
                    sectionUncertainFlag = (explicitSec == null && enriched.questionType == com.example.domain.model.QuestionType.DIRECT)
                )
            }
        }

        for (line in rawLines) {
            val trimmed = line.trim()
            if (trimmed.isEmpty()) {
                if (blocks.isNotEmpty() && blocks.last().isNotEmpty()) {
                    blocks.add(mutableListOf())
                }
                continue
            }
            val currentBlock = blocks.lastOrNull()
            val startsNewQuestion = qStartRegex.containsMatchIn(trimmed)
            val currentHasContent = currentBlock != null && currentBlock.isNotEmpty()
            val currentHasAnswer = currentBlock?.any { ansLineRegex.containsMatchIn(it) } == true
            val currentHasOptionsOrBody = currentBlock != null && currentBlock.size >= 1 &&
                qStartRegex.containsMatchIn(currentBlock.first())

            if (startsNewQuestion && currentHasContent && (currentHasAnswer || currentHasOptionsOrBody)) {
                blocks.add(mutableListOf(trimmed))
            } else {
                if (blocks.isEmpty()) blocks.add(mutableListOf())
                blocks.last().add(trimmed)
            }
        }

        val optionRegex = Regex("""^(?:[أابجدهـ]|[1-4]|[A-Da-d])\s*[).:\-]\s*(.+)$""")
        val answerPrefixRegex = Regex("""^(?:ج|جواب|الإجابة|الاجابة|الإجابة الصحيحة|answer)\s*[:\-]\s*(.*)$""", RegexOption.IGNORE_CASE)
        val sectionPrefixRegex = Regex("""^(?:فقرة|الفقرة|section)\s*[:\-]\s*(\d+)$""", RegexOption.IGNORE_CASE)
        val dayPrefixRegex = Regex("""^(?:يوم|اليوم|day)\s*[:\-]\s*(\d+)$""", RegexOption.IGNORE_CASE)
        val qPrefixRegex = Regex("""^(?:س\s*[:\-]\s*|سؤال\s*\d*\s*[:\-]\s*|\d+\s*[).\-]\s+)""")

        return blocks.filter { it.isNotEmpty() }.mapIndexed { idx, block ->
            val questionLines = mutableListOf<String>()
            val options = mutableListOf<String>()
            var answer = ""
            var explicitSection: Int? = null
            var targetDayId: Int? = null

            for (line in block) {
                sectionPrefixRegex.matchEntire(line)?.let {
                    explicitSection = it.groupValues[1].toIntOrNull()?.takeIf { s -> s in 1..9 }
                    return@let
                }?.also { continue }
                dayPrefixRegex.matchEntire(line)?.let {
                    targetDayId = it.groupValues[1].toIntOrNull()?.takeIf { d -> d in 1..30 }
                    return@let
                }?.also { continue }
                answerPrefixRegex.matchEntire(line)?.let {
                    answer = it.groupValues[1].trim()
                    return@let
                }?.also { continue }
                optionRegex.matchEntire(line)?.let {
                    if (questionLines.isNotEmpty()) {
                        options += it.groupValues[1].trim()
                        return@let
                    } else null
                }?.also { continue }
                val cleanedLine = if (questionLines.isEmpty()) line.replaceFirst(qPrefixRegex, "").trim() else line
                if (cleanedLine.isNotBlank()) questionLines += cleanedLine
            }

            val text = questionLines.joinToString(" ").trim()
            val sec = explicitSection ?: 0
            val enriched = SmartQuestionClassifier.enrich(
                raw = QuestionImport(
                    sectionId = sec,
                    text = text,
                    correctAnswer = answer,
                    options = options.take(4),
                    targetDayId = targetDayId
                ),
                allowInferSection = (explicitSection == null),
                smartClassify = smartClassify
            ).let { q -> q.copy(points = defaultPointsFor(q.sectionId)) }

            QuestionQualityAndDedupEngine.evaluateItem(
                raw = enriched,
                sourceLabel = "كتلة ${idx + 1}",
                sectionUncertainFlag = (explicitSection == null && enriched.questionType == com.example.domain.model.QuestionType.DIRECT)
            )
        }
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
}
