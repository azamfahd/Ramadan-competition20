package com.example.data.io

import com.example.domain.model.QuestionCategories
import com.example.domain.model.QuestionImport
import com.example.domain.model.QuestionType
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import java.io.ByteArrayInputStream
import java.io.StringReader
import java.util.zip.ZipInputStream

/**
 * Pure-Kotlin XLSX parser (reads xl/sharedStrings.xml + first worksheet XML without external POI dependency).
 */
class XlsxQuestionParser : QuestionParser {

    override val supportedExtensions: List<String> = listOf("xlsx")

    override fun parse(content: String): ParseResult = ParseResult(
        valid = emptyList(),
        errors = listOf(ParseError(0, "ملف XLSX ثنائي يجب قراءته عبر بايتات الملف"))
    )

    fun parseBytes(bytes: ByteArray, smartClassify: Boolean = true): ParseResult {
        val entries = mutableMapOf<String, ByteArray>()
        try {
            ZipInputStream(ByteArrayInputStream(bytes)).use { zis ->
                var entry = zis.nextEntry
                while (entry != null) {
                    if (!entry.isDirectory) {
                        entries[entry.name] = zis.readBytes()
                    }
                    entry = zis.nextEntry
                }
            }
        } catch (e: Exception) {
            return ParseResult(emptyList(), listOf(ParseError(0, "ملف Excel غير صالح: ${e.message}")))
        }

        val sharedStrings = entries["xl/sharedStrings.xml"]?.let(::parseSharedStrings).orEmpty()
        val sheetBytes = entries["xl/worksheets/sheet1.xml"]
            ?: entries.entries.firstOrNull { it.key.startsWith("xl/worksheets/sheet") && it.key.endsWith(".xml") }?.value
            ?: return ParseResult(emptyList(), listOf(ParseError(0, "لم يتم العثور على ورقة عمل داخل ملف XLSX")))

        val rows = try {
            parseSheetRows(sheetBytes, sharedStrings)
        } catch (e: Exception) {
            return ParseResult(emptyList(), listOf(ParseError(0, "تعذر قراءة جدول Excel: ${e.message}")))
        }

        if (rows.size < 2) {
            return ParseResult(emptyList(), listOf(ParseError(0, "ملف Excel فارغ أو يحتوي على الترويسة فقط")))
        }

        val headers = rows.first().map { it.trim().lowercase() }
        val idxSection = headers.indexOfFirst { it in listOf("section_id", "section", "الفقرة", "رقم الفقرة") }
        val idxAxis = headers.indexOfFirst { it in listOf("axis", "المحور") }
        val idxText = headers.indexOfFirst { it in listOf("text", "question", "السؤال", "نص السؤال") }
        val idxAnswer = headers.indexOfFirst { it in listOf("correct_answer", "correctanswer", "answer", "الإجابة", "الاجابة") }
        val idxDifficulty = headers.indexOfFirst { it in listOf("difficulty", "الصعوبة") }
        val idxPoints = headers.indexOfFirst { it in listOf("points", "النقاط") }
        val idxType = headers.indexOfFirst { it in listOf("type", "question_type", "النوع", "نوع السؤال") }
        val idxCategory = headers.indexOfFirst { it in listOf("category", "التصنيف") }
        val idxOpt1 = headers.indexOfFirst { it in listOf("option1", "opt1", "اختيار1", "الخيار1") }
        val idxOpt2 = headers.indexOfFirst { it in listOf("option2", "opt2", "اختيار2", "الخيار2") }
        val idxOpt3 = headers.indexOfFirst { it in listOf("option3", "opt3", "اختيار3", "الخيار3") }
        val idxOpt4 = headers.indexOfFirst { it in listOf("option4", "opt4", "اختيار4", "الخيار4") }
        val idxCorrectOpt = headers.indexOfFirst { it in listOf("correct_option", "correctoption", "رقم الإجابة") }
        val idxSurah = headers.indexOfFirst { it in listOf("surah", "surah_name", "السورة", "اسم السورة") }
        val idxAyah = headers.indexOfFirst { it in listOf("ayah", "ayah_number", "الآية", "رقم الآية") }
        val idxLetter = headers.indexOfFirst { it in listOf("required_letter", "letter", "الحرف") }
        val idxDay = headers.indexOfFirst { it in listOf("day_id", "day", "اليوم") }
        val idxExplanation = headers.indexOfFirst { it in listOf("explanation", "الشرح") }
        val idxRef = headers.indexOfFirst { it in listOf("reference", "source_reference", "المصدر") }

        if (idxText == -1) {
            return ParseResult(
                emptyList(),
                listOf(ParseError(1, "الترويسة يجب أن تحتوي على عمود السؤال (text أو السؤال)"))
            )
        }

        val valid = mutableListOf<ParsedQuestion>()
        val errors = mutableListOf<ParseError>()

        rows.drop(1).forEachIndexed { i, cols ->
            val rowNum = i + 2
            if (cols.all { it.isBlank() }) return@forEachIndexed

            fun col(idx: Int): String? = if (idx in cols.indices) cols[idx].trim().ifEmpty { null } else null

            try {
                val text = col(idxText) ?: throw IllegalArgumentException("نص السؤال مفقود")
                val options = listOfNotNull(col(idxOpt1), col(idxOpt2), col(idxOpt3), col(idxOpt4))
                val correctOptRaw = col(idxCorrectOpt)?.toIntOrNull()
                val rawAnswer = col(idxAnswer) ?: run {
                    if (correctOptRaw != null && (correctOptRaw - 1) in options.indices) {
                        options[correctOptRaw - 1]
                    } else {
                        throw IllegalArgumentException("الإجابة الصحيحة مفقودة")
                    }
                }

                val explicitSection = if (idxSection != -1) {
                    val sStr = col(idxSection) ?: throw IllegalArgumentException("section_id مفقود")
                    val sInt = sStr.toDoubleOrNull()?.toInt() ?: throw IllegalArgumentException("section_id ليس رقماً: $sStr")
                    if (sInt !in 1..9) throw IllegalArgumentException("section_id خارج النطاق 1..9: $sInt")
                    sInt
                } else {
                    0 // allow SmartQuestionClassifier to infer
                }

                val qType = SmartQuestionClassifier.parseQuestionType(col(idxType)) ?: QuestionType.DIRECT
                val difficulty = (col(idxDifficulty)?.toDoubleOrNull()?.toInt() ?: 1).coerceIn(1, 3)
                val baseImport = QuestionImport(
                    sectionId = explicitSection,
                    axisName = if (explicitSection == 1) col(idxAxis) else null,
                    text = text,
                    correctAnswer = rawAnswer,
                    difficulty = difficulty,
                    points = (col(idxPoints)?.toDoubleOrNull()?.toInt() ?: defaultPointsFor(explicitSection)).coerceAtLeast(1),
                    questionType = qType,
                    category = col(idxCategory) ?: QuestionCategories.defaults.first(),
                    options = options,
                    correctOptionIndex = correctOptRaw?.let { (it - 1).coerceIn(0, (options.size - 1).coerceAtLeast(0)) },
                    requiredLetter = col(idxLetter),
                    surahName = col(idxSurah),
                    ayahNumber = col(idxAyah),
                    explanation = col(idxExplanation),
                    sourceReference = col(idxRef),
                    targetDayId = col(idxDay)?.toDoubleOrNull()?.toInt()?.takeIf { it in 1..30 }
                )

                val enriched = SmartQuestionClassifier.enrich(
                    raw = baseImport,
                    allowInferSection = (idxSection == -1),
                    smartClassify = smartClassify
                ).let { q ->
                    if (col(idxPoints) == null) q.copy(points = defaultPointsFor(q.sectionId)) else q
                }

                valid += ParsedQuestion(rowNumber = rowNum, data = enriched)
            } catch (e: Exception) {
                errors += ParseError(rowNum, e.message ?: "خطأ في الصف")
            }
        }

        return ParseResult(valid, errors)
    }

    fun parseBytesForReview(
        bytes: ByteArray,
        smartClassify: Boolean = true
    ): List<com.example.domain.model.QuestionReviewItem> {
        val result = parseBytes(bytes, smartClassify = smartClassify)
        if (result.errors.isEmpty()) {
            return result.valid.map { parsed ->
                QuestionQualityAndDedupEngine.evaluateItem(
                    raw = parsed.data,
                    sourceLabel = "صف Excel ${parsed.rowNumber}"
                )
            }
        }
        // Fallback: re-read worksheet rows directly so rows missing answer/section appear in Review Inbox
        val sheets = readWorksheetRows(bytes)
        if (sheets.size < 2) {
            return result.valid.map { parsed ->
                QuestionQualityAndDedupEngine.evaluateItem(
                    raw = parsed.data,
                    sourceLabel = "صف Excel ${parsed.rowNumber}"
                )
            }
        }
        val headers = sheets[0].map { it.trim().lowercase() }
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

        return sheets.drop(1).mapIndexedNotNull { i, row ->
            fun col(idx: Int): String? =
                if (idx in row.indices) row[idx].trim().takeIf { it.isNotEmpty() } else null
            val text = col(idxText).orEmpty()
            val options = listOfNotNull(col(idxOpt1), col(idxOpt2), col(idxOpt3), col(idxOpt4))
            val correctOptRaw = col(idxCorrectOpt)?.toDoubleOrNull()?.toInt()
            val rawAnswer = col(idxAnswer) ?: correctOptRaw
                ?.takeIf { (it - 1) in options.indices }
                ?.let { options[it - 1] }
                .orEmpty()
            if (text.isBlank() && rawAnswer.isBlank() && options.isEmpty()) return@mapIndexedNotNull null
            val explicitSec = col(idxSection)?.toDoubleOrNull()?.toInt()?.takeIf { it in 1..9 }
            val explicitPoints = col(idxPoints)?.toDoubleOrNull()?.toInt()
            val baseImport = QuestionImport(
                sectionId = explicitSec ?: 0,
                axisName = if (explicitSec == 1) col(idxAxis) else null,
                text = text,
                correctAnswer = rawAnswer,
                difficulty = (col(idxDifficulty)?.toDoubleOrNull()?.toInt() ?: 1).coerceIn(1, 3),
                points = (explicitPoints ?: defaultPointsFor(explicitSec ?: 0)).coerceAtLeast(1),
                questionType = SmartQuestionClassifier.parseQuestionType(col(idxType)) ?: QuestionType.DIRECT,
                category = col(idxCategory) ?: QuestionCategories.defaults.first(),
                options = options,
                correctOptionIndex = correctOptRaw?.let { it - 1 }?.takeIf { it in options.indices },
                requiredLetter = col(idxLetter),
                surahName = col(idxSurah),
                ayahNumber = col(idxAyah),
                explanation = col(idxExplanation),
                sourceReference = col(idxRef),
                targetDayId = col(idxDay)?.toDoubleOrNull()?.toInt()?.takeIf { it in 1..30 }
            )
            val enriched = SmartQuestionClassifier.enrich(
                raw = baseImport,
                allowInferSection = (explicitSec == null),
                smartClassify = smartClassify
            ).let { q -> if (explicitPoints == null) q.copy(points = defaultPointsFor(q.sectionId)) else q }
            QuestionQualityAndDedupEngine.evaluateItem(
                raw = enriched,
                sourceLabel = "صف Excel ${i + 2}",
                sectionUncertainFlag = (explicitSec == null && enriched.questionType == QuestionType.DIRECT)
            )
        }
    }

    private fun readWorksheetRows(bytes: ByteArray): List<List<String>> {
        val entries = HashMap<String, ByteArray>()
        ZipInputStream(ByteArrayInputStream(bytes)).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                entries[entry.name] = zis.readBytes()
                entry = zis.nextEntry
            }
        }
        val sharedStrings = entries["xl/sharedStrings.xml"]?.let(::parseSharedStrings).orEmpty()
        val sheetBytes = entries["xl/worksheets/sheet1.xml"]
            ?: entries.entries.firstOrNull { it.key.startsWith("xl/worksheets/sheet") && it.key.endsWith(".xml") }?.value
            ?: return emptyList()
        return parseSheetRows(sheetBytes, sharedStrings)
    }

    private fun parseSharedStrings(bytes: ByteArray): List<String> {
        val result = mutableListOf<String>()
        val factory = XmlPullParserFactory.newInstance()
        val parser = factory.newPullParser()
        parser.setInput(StringReader(bytes.decodeToString()))
        var event = parser.eventType
        var inSi = false
        val current = StringBuilder()
        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> {
                    if (parser.name == "si") {
                        inSi = true
                        current.clear()
                    } else if (inSi && parser.name == "t") {
                        current.append(parser.nextText())
                    }
                }
                XmlPullParser.END_TAG -> {
                    if (parser.name == "si") {
                        result += current.toString()
                        inSi = false
                    }
                }
            }
            event = parser.next()
        }
        return result
    }

    private fun parseSheetRows(bytes: ByteArray, sharedStrings: List<String>): List<List<String>> {
        val rows = mutableListOf<List<String>>()
        val factory = XmlPullParserFactory.newInstance()
        val parser = factory.newPullParser()
        parser.setInput(StringReader(bytes.decodeToString()))

        var currentRow: MutableMap<Int, String>? = null
        var currentColIdx = 0
        var currentType: String? = null
        var currentVal = StringBuilder()
        var capturingV = false
        var capturingInlineT = false
        var maxCols = 0

        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> {
                    when (parser.name) {
                        "row" -> currentRow = mutableMapOf()
                        "c" -> {
                            val ref = parser.getAttributeValue(null, "r").orEmpty()
                            currentColIdx = columnIndexFromRef(ref).also {
                                if (it + 1 > maxCols) maxCols = it + 1
                            }
                            currentType = parser.getAttributeValue(null, "t")
                            currentVal.clear()
                        }
                        "v" -> capturingV = true
                        "t" -> if (currentType == "inlineStr") capturingInlineT = true
                    }
                }
                XmlPullParser.TEXT -> {
                    if (capturingV || capturingInlineT) {
                        currentVal.append(parser.text)
                    }
                }
                XmlPullParser.END_TAG -> {
                    when (parser.name) {
                        "v" -> capturingV = false
                        "t" -> capturingInlineT = false
                        "c" -> {
                            val raw = currentVal.toString()
                            val resolved = when (currentType) {
                                "s" -> raw.toIntOrNull()?.let { sharedStrings.getOrNull(it) } ?: ""
                                "b" -> if (raw == "1") "صح" else "خطأ"
                                else -> raw
                            }
                            currentRow?.put(currentColIdx, resolved)
                        }
                        "row" -> {
                            currentRow?.let { map ->
                                val rowSize = maxOf(maxCols, (map.keys.maxOrNull() ?: 0) + 1)
                                rows += (0 until rowSize).map { map[it] ?: "" }
                            }
                            currentRow = null
                        }
                    }
                }
            }
            event = parser.next()
        }
        return rows
    }

    private fun columnIndexFromRef(ref: String): Int {
        var col = 0
        for (ch in ref) {
            if (ch.isLetter()) {
                col = col * 26 + (ch.uppercaseChar() - 'A' + 1)
            } else {
                break
            }
        }
        return (col - 1).coerceAtLeast(0)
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
