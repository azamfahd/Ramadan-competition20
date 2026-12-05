package com.example.data.repository

import android.content.Context
import androidx.core.content.FileProvider
import com.example.data.io.ExcelExporter
import com.example.data.io.PdfExporter
import com.example.data.local.dao.ContestantDao
import com.example.data.local.dao.ScoreTransactionDao
import com.example.data.local.dao.TeamDao
import com.example.data.mapper.ContestantMapper
import com.example.data.mapper.ScoreTransactionMapper
import com.example.data.mapper.TeamMapper
import com.example.domain.model.Contestant
import com.example.domain.model.ExportFormat
import com.example.domain.model.ScoreTransaction
import com.example.domain.model.Team
import com.example.domain.repository.ExportRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class ExportRepositoryImpl(
    private val context: Context,
    private val teamDao: TeamDao,
    private val contestantDao: ContestantDao,
    private val scoreTransactionDao: ScoreTransactionDao,
    private val pdfExporter: PdfExporter,
    private val excelExporter: ExcelExporter,
    private val teamMapper: TeamMapper = TeamMapper(),
    private val contestantMapper: ContestantMapper = ContestantMapper(),
    private val txMapper: ScoreTransactionMapper = ScoreTransactionMapper()
) : ExportRepository {

    override suspend fun exportFullReport(format: ExportFormat): Result<String> =
        withContext(Dispatchers.IO) {
            runCatching {
                val teams = teamDao.observeAllOrderedByPoints().first().map(teamMapper::toDomain)
                val contestants = contestantDao.observeAllOrderedByPoints().first().map(contestantMapper::toDomain)
                val transactions = scoreTransactionDao.getAllOrdered().map(txMapper::toDomain)

                val file = when (format) {
                    ExportFormat.PDF -> pdfExporter.export(teams, contestants, transactions)
                    ExportFormat.EXCEL -> excelExporter.export(teams, contestants, transactions)
                    ExportFormat.CSV -> exportCsv(teams, contestants, transactions)
                    ExportFormat.JSON -> exportJson(teams, contestants, transactions)
                }

                FileProvider.getUriForFile(
                    context,
                    "${context.packageName}.fileprovider",
                    file
                ).toString()
            }
        }

    private fun exportCsv(
        teams: List<Team>,
        contestants: List<Contestant>,
        transactions: List<ScoreTransaction>
    ): File {
        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val file = File(dir, "ramadan_report_$stamp.csv")
        val teamNames = teams.associate { it.id to it.name }

        val sb = StringBuilder("\uFEFF")
        sb.appendLine("type,id,name,team,points,day_id,section_id,reason,reversed")
        teams.forEach { t ->
            sb.appendLine("TEAM,${t.id},${csvEscape(t.name)},,${t.totalPoints},,,,")
        }
        contestants.forEach { c ->
            sb.appendLine("CONTESTANT,${c.id},${csvEscape(c.name)},${csvEscape(teamNames[c.teamId].orEmpty())},${c.totalPoints},,,,")
        }
        transactions.forEach { tx ->
            val teamName = tx.teamId?.let { teamNames[it].orEmpty() }.orEmpty()
            sb.appendLine(
                "TX,${tx.id},,${csvEscape(teamName)},${tx.delta},${tx.dayId},${tx.sectionId},${csvEscape(tx.reason)},${tx.isReversed}"
            )
        }
        file.writeText(sb.toString(), Charsets.UTF_8)
        return file
    }

    private fun exportJson(
        teams: List<Team>,
        contestants: List<Contestant>,
        transactions: List<ScoreTransaction>
    ): File {
        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val file = File(dir, "ramadan_report_$stamp.json")

        val root = JSONObject().apply {
            put("exportedAt", stamp)
            put(
                "teams",
                JSONArray().apply {
                    teams.forEach { t ->
                        put(JSONObject().apply {
                            put("id", t.id)
                            put("name", t.name)
                            put("totalPoints", t.totalPoints)
                        })
                    }
                }
            )
            put(
                "contestants",
                JSONArray().apply {
                    contestants.forEach { c ->
                        put(JSONObject().apply {
                            put("id", c.id)
                            put("teamId", c.teamId)
                            put("name", c.name)
                            put("totalPoints", c.totalPoints)
                        })
                    }
                }
            )
            put(
                "transactions",
                JSONArray().apply {
                    transactions.forEach { tx ->
                        put(JSONObject().apply {
                            put("id", tx.id)
                            put("dayId", tx.dayId)
                            put("sectionId", tx.sectionId)
                            put("teamId", tx.teamId ?: JSONObject.NULL)
                            put("contestantId", tx.contestantId ?: JSONObject.NULL)
                            put("delta", tx.delta)
                            put("reason", tx.reason)
                            put("isReversed", tx.isReversed)
                        })
                    }
                }
            )
        }
        file.writeText(root.toString(2), Charsets.UTF_8)
        return file
    }

    private fun csvEscape(value: String): String {
        val cleaned = value.replace("\"", "\"\"")
        return "\"$cleaned\""
    }
}
