package com.example.data.io

import android.content.Context
import com.example.domain.model.Contestant
import com.example.domain.model.ScoreTransaction
import com.example.domain.model.Team
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/**
 * مُصدِّر Excel (.xlsx) خالص بلغة Kotlin باستخدام تنسيق OpenXML القياسي (Zip + XML)
 * بدون الحاجة إلى مكتبات ثقيلة، ويفتح مباشرة في Microsoft Excel وGoogle Sheets.
 */
class ExcelExporter(private val context: Context) {

    fun export(
        teams: List<Team>,
        contestants: List<Contestant>,
        transactions: List<ScoreTransaction> = emptyList()
    ): File {
        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val file = File(dir, "ramadan_report_$stamp.xlsx")

        val teamNames = teams.associate { it.id to it.name }
        val contestantNames = contestants.associate { it.id to it.name }

        val teamRows = buildList {
            add(listOf("الترتيب", "الفريق", "النقاط"))
            teams.forEachIndexed { idx, t ->
                add(listOf(idx + 1, t.name, t.totalPoints))
            }
        }

        val contestantRows = buildList {
            add(listOf("الترتيب", "الاسم", "الفريق", "النقاط"))
            contestants.forEachIndexed { idx, c ->
                add(listOf(idx + 1, c.name, teamNames[c.teamId] ?: "—", c.totalPoints))
            }
        }

        val txRows = buildList {
            add(listOf("المعرف", "اليوم", "الفقرة", "الفريق", "المتسابق", "التغيير", "السبب", "الحالة"))
            transactions.forEach { tx ->
                add(
                    listOf(
                        tx.id,
                        tx.dayId,
                        tx.sectionId,
                        tx.teamId?.let { teamNames[it] ?: "فريق $it" } ?: "—",
                        tx.contestantId?.let { contestantNames[it] ?: "متسابق $it" } ?: "—",
                        tx.delta,
                        tx.reason,
                        if (tx.isReversed) "معكوسة" else "فعّالة"
                    )
                )
            }
        }

        val sheets = listOf(
            "الفرق" to teamRows,
            "المتسابقون" to contestantRows,
            "حركات النقاط" to txRows
        )

        ZipOutputStream(file.outputStream().buffered()).use { zip ->
            writeZipEntry(zip, "[Content_Types].xml", contentTypesXml(sheets.size))
            writeZipEntry(zip, "_rels/.rels", rootRelsXml())
            writeZipEntry(zip, "xl/workbook.xml", workbookXml(sheets.map { it.first }))
            writeZipEntry(zip, "xl/_rels/workbook.xml.rels", workbookRelsXml(sheets.size))
            writeZipEntry(zip, "xl/styles.xml", stylesXml())
            sheets.forEachIndexed { idx, (_, rows) ->
                writeZipEntry(zip, "xl/worksheets/sheet${idx + 1}.xml", sheetXml(rows))
            }
        }

        return file
    }

    private fun writeZipEntry(zip: ZipOutputStream, name: String, content: String) {
        zip.putNextEntry(ZipEntry(name))
        zip.write(content.toByteArray(Charsets.UTF_8))
        zip.closeEntry()
    }

    private fun contentTypesXml(sheetCount: Int): String = buildString {
        append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
        append("""<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">""")
        append("""<Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>""")
        append("""<Default Extension="xml" ContentType="application/xml"/>""")
        append("""<Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>""")
        append("""<Override PartName="/xl/styles.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml"/>""")
        for (i in 1..sheetCount) {
            append("""<Override PartName="/xl/worksheets/sheet$i.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>""")
        }
        append("""</Types>""")
    }

    private fun rootRelsXml(): String = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/>
</Relationships>"""

    private fun workbookXml(sheetNames: List<String>): String = buildString {
        append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
        append("""<workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">""")
        append("""<sheets>""")
        sheetNames.forEachIndexed { idx, name ->
            append("""<sheet name="${escapeXml(name)}" sheetId="${idx + 1}" r:id="rId${idx + 1}"/>""")
        }
        append("""</sheets></workbook>""")
    }

    private fun workbookRelsXml(sheetCount: Int): String = buildString {
        append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
        append("""<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">""")
        for (i in 1..sheetCount) {
            append("""<Relationship Id="rId$i" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet$i.xml"/>""")
        }
        append("""<Relationship Id="rId${sheetCount + 1}" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles" Target="styles.xml"/>""")
        append("""</Relationships>""")
    }

    private fun stylesXml(): String = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<styleSheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">
  <fonts count="2">
    <font><sz val="11"/><name val="Arial"/></font>
    <font><b/><sz val="11"/><name val="Arial"/></font>
  </fonts>
  <fills count="3">
    <fill><patternFill patternType="none"/></fill>
    <fill><patternFill patternType="gray125"/></fill>
    <fill><patternFill patternType="solid"><fgColor rgb="FFE6F4EA"/></patternFill></fill>
  </fills>
  <borders count="1"><border/></borders>
  <cellStyleXfs count="1"><xf numFmtId="0" fontId="0" fillId="0" borderId="0"/></cellStyleXfs>
  <cellXfs count="2">
    <xf numFmtId="0" fontId="0" fillId="0" borderId="0" xfId="0"/>
    <xf numFmtId="0" fontId="1" fillId="2" borderId="0" xfId="0" applyFont="1" applyFill="1"/>
  </cellXfs>
</styleSheet>"""

    private fun sheetXml(rows: List<List<Any>>): String = buildString {
        append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
        append("""<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">""")
        append("""<sheetViews><sheetView rightToLeft="1" workbookViewId="0"/></sheetViews>""")
        append("""<sheetData>""")
        rows.forEachIndexed { rIdx, row ->
            val rowNum = rIdx + 1
            val styleAttr = if (rIdx == 0) """ s="1"""" else ""
            append("""<row r="$rowNum">""")
            row.forEachIndexed { cIdx, value ->
                val ref = "${colLetter(cIdx)}$rowNum"
                when (value) {
                    is Number -> append("""<c r="$ref"$styleAttr><v>$value</v></c>""")
                    else -> append("""<c r="$ref" t="inlineStr"$styleAttr><is><t>${escapeXml(value.toString())}</t></is></c>""")
                }
            }
            append("""</row>""")
        }
        append("""</sheetData></worksheet>""")
    }

    private fun colLetter(index: Int): String {
        var n = index
        val sb = StringBuilder()
        while (n >= 0) {
            sb.insert(0, ('A' + (n % 26)))
            n = n / 26 - 1
        }
        return sb.toString()
    }

    private fun escapeXml(input: String): String = input
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")
        .replace("'", "&apos;")
}
