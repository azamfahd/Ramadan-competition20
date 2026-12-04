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
import com.example.domain.model.ExportFormat
import com.example.domain.repository.ExportRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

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
                }

                FileProvider.getUriForFile(
                    context,
                    "${context.packageName}.fileprovider",
                    file
                ).toString()
            }
        }
}
