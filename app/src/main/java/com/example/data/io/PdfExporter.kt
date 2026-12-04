package com.example.data.io

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import android.text.Layout
import android.text.StaticLayout
import android.text.TextDirectionHeuristics
import android.text.TextPaint
import com.example.domain.model.Contestant
import com.example.domain.model.ScoreTransaction
import com.example.domain.model.Team
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class PdfExporter(private val context: Context) {

    fun export(
        teams: List<Team>,
        contestants: List<Contestant>,
        transactions: List<ScoreTransaction> = emptyList()
    ): File {
        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val file = File(dir, "ramadan_report_$stamp.pdf")

        val doc = PdfDocument()
        val pageWidth = 595
        val pageHeight = 842
        val marginX = 40
        val contentWidth = pageWidth - marginX * 2
        val bottomLimit = pageHeight - 48f

        val titlePaint = TextPaint().apply {
            textSize = 22f
            isAntiAlias = true
            color = Color.rgb(11, 110, 79)
            isFakeBoldText = true
        }
        val headerPaint = TextPaint().apply {
            textSize = 15f
            isAntiAlias = true
            color = Color.rgb(33, 37, 41)
            isFakeBoldText = true
        }
        val bodyPaint = TextPaint().apply {
            textSize = 12f
            isAntiAlias = true
            color = Color.BLACK
        }
        val mutedPaint = TextPaint().apply {
            textSize = 10f
            isAntiAlias = true
            color = Color.DKGRAY
        }
        val linePaint = Paint().apply {
            color = Color.LTGRAY
            strokeWidth = 1f
        }

        var pageNumber = 1
        var page = doc.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create())
        var y = 44f

        fun newPage() {
            doc.finishPage(page)
            pageNumber++
            page = doc.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create())
            y = 44f
        }

        fun drawRtlText(text: String, paint: TextPaint, extraSpaceAfter: Float = 6f) {
            val layout = StaticLayout.Builder
                .obtain(text, 0, text.length, paint, contentWidth)
                .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                .setTextDirection(TextDirectionHeuristics.RTL)
                .setLineSpacing(2f, 1f)
                .setIncludePad(false)
                .build()

            if (y + layout.height > bottomLimit) {
                newPage()
            }
            val canvas: Canvas = page.canvas
            canvas.save()
            canvas.translate(marginX.toFloat(), y)
            layout.draw(canvas)
            canvas.restore()
            y += layout.height + extraSpaceAfter
        }

        fun drawDivider() {
            if (y + 12f > bottomLimit) newPage()
            page.canvas.drawLine(marginX.toFloat(), y, (pageWidth - marginX).toFloat(), y, linePaint)
            y += 12f
        }

        val now = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date())
        drawRtlText("تقرير المسابقة الرمضانية", titlePaint, 4f)
        drawRtlText("تاريخ التقرير: $now", mutedPaint, 8f)
        drawDivider()

        drawRtlText("أولاً: ترتيب الفرق", headerPaint, 8f)
        if (teams.isEmpty()) {
            drawRtlText("لا توجد فرق مسجلة.", bodyPaint)
        } else {
            teams.forEachIndexed { idx, team ->
                drawRtlText("${idx + 1}. ${team.name} — ${team.totalPoints} نقطة", bodyPaint)
            }
        }
        y += 8f
        drawDivider()

        drawRtlText("ثانياً: ترتيب المتسابقين", headerPaint, 8f)
        val teamNames = teams.associate { it.id to it.name }
        if (contestants.isEmpty()) {
            drawRtlText("لا يوجد متسابقون لديهم نقاط بعد.", bodyPaint)
        } else {
            contestants.forEachIndexed { idx, contestant ->
                val teamLabel = teamNames[contestant.teamId] ?: "فريق ${contestant.teamId}"
                drawRtlText(
                    "${idx + 1}. ${contestant.name} ($teamLabel) — ${contestant.totalPoints} نقطة",
                    bodyPaint
                )
            }
        }

        if (transactions.isNotEmpty()) {
            y += 8f
            drawDivider()
            drawRtlText("ثالثاً: سجل حركات النقاط (${transactions.size})", headerPaint, 8f)
            transactions.forEach { tx ->
                val teamLabel = tx.teamId?.let { teamNames[it] ?: "فريق $it" } ?: "—"
                val deltaText = if (tx.delta > 0) "+${tx.delta}" else "${tx.delta}"
                val statusTag = if (tx.isReversed) " [ملغاة]" else ""
                drawRtlText(
                    "اليوم ${tx.dayId} | فقرة ${tx.sectionId} | $teamLabel | $deltaText | ${tx.reason}$statusTag",
                    mutedPaint,
                    4f
                )
            }
        }

        doc.finishPage(page)
        file.outputStream().use { doc.writeTo(it) }
        doc.close()
        return file
    }
}
