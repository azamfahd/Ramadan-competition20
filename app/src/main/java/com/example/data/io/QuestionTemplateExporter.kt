package com.example.data.io

import android.content.Context
import androidx.core.content.FileProvider
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class QuestionTemplateExporter(private val context: Context) {

    fun exportTemplate(formatExt: String): String {
        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val file = when (formatExt.lowercase()) {
            "json" -> File(dir, "ramadan_questions_template.json").apply {
                writeText(sampleJsonTemplate(), Charsets.UTF_8)
            }
            "xlsx" -> File(dir, "ramadan_questions_template.xlsx").apply {
                writeBytes(buildSampleXlsxBytes())
            }
            else -> File(dir, "ramadan_questions_template.csv").apply {
                writeText("\uFEFF" + sampleCsvTemplate(), Charsets.UTF_8)
            }
        }
        return FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        ).toString()
    }

    private fun sampleCsvTemplate(): String = """
        section_id,axis,type,category,text,correct_answer,option1,option2,option3,option4,correct_option,surah,ayah,required_letter,difficulty,points,day_id
        1,الفقه,direct,فقه وعبادات,ما حكم السحور في رمضان؟,سنة مؤكدة,,,,,,,1,2,1
        4,,mcq,سيرة وتاريخ,في أي عام هجري فُرض الصيام؟,السنة الثانية,السنة الأولى,السنة الثانية,السنة الثالثة,السنة الرابعة,2,,,,2,5,1
        8,,quran,قرآن وتفسير,اذكر الآية التي تبين حكمة فرض الصيام ولعلهم يتقون,يَا أَيُّهَا الَّذِينَ آمَنُوا كُتِبَ عَلَيْكُمُ الصِّيَامُ كَمَا كُتِبَ عَلَى الَّذِينَ مِن قَبْلِكُمْ لَعَلَّكُمْ تَتَّقُونَ,,,,,,البقرة,183,,2,3,1
        5,,true_false,ثقافة عامة,ليلة القدر خير من ألف شهر,صح,,,,,,,,,,1,1,1
    """.trimIndent()

    private fun sampleJsonTemplate(): String = """
        [
          {
            "sectionId": 1,
            "axis": "الفقه",
            "questionType": "direct",
            "category": "فقه وعبادات",
            "text": "ما حكم السحور في رمضان؟",
            "correctAnswer": "سنة مؤكدة",
            "difficulty": 1,
            "points": 2,
            "dayId": 1
          },
          {
            "sectionId": 4,
            "questionType": "mcq",
            "category": "سيرة وتاريخ",
            "text": "في أي عام هجري فُرض الصيام؟",
            "options": ["السنة الأولى", "السنة الثانية", "السنة الثالثة", "السنة الرابعة"],
            "correctOptionIndex": 1,
            "correctAnswer": "السنة الثانية",
            "difficulty": 2,
            "points": 5,
            "dayId": 1
          },
          {
            "sectionId": 8,
            "questionType": "quran",
            "category": "قرآن وتفسير",
            "text": "اذكر الآية الدالة على فرض الصيام على المسلمين ومن قبلهم",
            "surahName": "البقرة",
            "ayahNumber": "183",
            "correctAnswer": "يَا أَيُّهَا الَّذِينَ آمَنُوا كُتِبَ عَلَيْكُمُ الصِّيَامُ...",
            "difficulty": 2,
            "points": 3,
            "dayId": 1
          }
        ]
    """.trimIndent()

    fun buildSampleXlsxBytes(): ByteArray {
        val rows = listOf(
            listOf("section_id", "axis", "type", "category", "text", "correct_answer", "option1", "option2", "option3", "option4", "correct_option", "surah", "ayah", "difficulty", "points", "day_id"),
            listOf("1", "الفقه", "direct", "فقه وعبادات", "ما حكم السحور في رمضان؟", "سنة مؤكدة", "", "", "", "", "", "", "", "1", "2", "1"),
            listOf("4", "", "mcq", "سيرة وتاريخ", "في أي عام هجري فُرض الصيام؟", "السنة الثانية", "السنة الأولى", "السنة الثانية", "السنة الثالثة", "السنة الرابعة", "2", "", "", "2", "5", "1"),
            listOf("8", "", "quran", "قرآن وتفسير", "اذكر الآية التي تبين فرض الصيام", "كتب عليكم الصيام...", "", "", "", "", "", "البقرة", "183", "2", "3", "1")
        )
        return buildMinimalXlsx(rows)
    }

    private fun buildMinimalXlsx(rows: List<List<String>>): ByteArray {
        val out = ByteArrayOutputStream()
        ZipOutputStream(out).use { zos ->
            zos.putNextEntry(ZipEntry("[Content_Types].xml"))
            zos.write(
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
                <Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
                  <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
                  <Default Extension="xml" ContentType="application/xml"/>
                  <Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>
                  <Override PartName="/xl/worksheets/sheet1.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>
                </Types>""".trimIndent().toByteArray(Charsets.UTF_8)
            )
            zos.closeEntry()

            zos.putNextEntry(ZipEntry("_rels/.rels"))
            zos.write(
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
                <Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
                  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/>
                </Relationships>""".trimIndent().toByteArray(Charsets.UTF_8)
            )
            zos.closeEntry()

            zos.putNextEntry(ZipEntry("xl/workbook.xml"))
            zos.write(
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
                <workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">
                  <sheets><sheet name="Questions" sheetId="1" r:id="rId1"/></sheets>
                </workbook>""".trimIndent().toByteArray(Charsets.UTF_8)
            )
            zos.closeEntry()

            zos.putNextEntry(ZipEntry("xl/_rels/workbook.xml.rels"))
            zos.write(
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
                <Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
                  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet1.xml"/>
                </Relationships>""".trimIndent().toByteArray(Charsets.UTF_8)
            )
            zos.closeEntry()

            zos.putNextEntry(ZipEntry("xl/worksheets/sheet1.xml"))
            val sheetXml = buildString {
                append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
                append("""<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main"><sheetData>""")
                rows.forEachIndexed { rIdx, cols ->
                    val rowNum = rIdx + 1
                    append("""<row r="$rowNum">""")
                    cols.forEachIndexed { cIdx, value ->
                        if (value.isNotEmpty()) {
                            val ref = "${colLetter(cIdx)}$rowNum"
                            val escaped = xmlEscape(value)
                            append("""<c r="$ref" t="inlineStr"><is><t>$escaped</t></is></c>""")
                        }
                    }
                    append("""</row>""")
                }
                append("""</sheetData></worksheet>""")
            }
            zos.write(sheetXml.toByteArray(Charsets.UTF_8))
            zos.closeEntry()
        }
        return out.toByteArray()
    }

    private fun colLetter(index: Int): String {
        var n = index + 1
        val sb = StringBuilder()
        while (n > 0) {
            val rem = (n - 1) % 26
            sb.append(('A'.code + rem).toChar())
            n = (n - 1) / 26
        }
        return sb.reverse().toString()
    }

    private fun xmlEscape(text: String): String = text
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")
        .replace("'", "&apos;")
}
