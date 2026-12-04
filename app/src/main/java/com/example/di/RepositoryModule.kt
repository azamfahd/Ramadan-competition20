package com.example.di

import android.content.Context
import com.example.data.io.CsvQuestionParser
import com.example.data.io.DatabaseBackupManager
import com.example.data.io.ExcelExporter
import com.example.data.io.JsonQuestionParser
import com.example.data.io.PdfExporter
import com.example.data.io.QuestionParser
import com.example.data.local.db.AppDatabase
import com.example.data.mapper.AxisMapper
import com.example.data.mapper.ContestantMapper
import com.example.data.mapper.DayMapper
import com.example.data.mapper.QuestionMapper
import com.example.data.mapper.ScoreTransactionMapper
import com.example.data.mapper.SessionAnswerMapper
import com.example.data.mapper.TeamMapper
import com.example.data.preferences.SettingsDataStore
import com.example.data.repository.AxisRepositoryImpl
import com.example.data.repository.BackupRepositoryImpl
import com.example.data.repository.ContestantRepositoryImpl
import com.example.data.repository.DayRepositoryImpl
import com.example.data.repository.ExportRepositoryImpl
import com.example.data.repository.LeaderboardRepositoryImpl
import com.example.data.repository.QuestionRepositoryImpl
import com.example.data.repository.ScoreRepositoryImpl
import com.example.data.repository.SessionRepositoryImpl
import com.example.data.repository.SettingsRepositoryImpl
import com.example.data.repository.TeamRepositoryImpl
import com.example.data.scoring.ScoreEngineImpl
import com.example.domain.repository.AxisRepository
import com.example.domain.repository.BackupRepository
import com.example.domain.repository.ContestantRepository
import com.example.domain.repository.DayRepository
import com.example.domain.repository.ExportRepository
import com.example.domain.repository.LeaderboardRepository
import com.example.domain.repository.QuestionRepository
import com.example.domain.repository.ScoreRepository
import com.example.domain.repository.SessionRepository
import com.example.domain.repository.SettingsRepository
import com.example.domain.repository.TeamRepository
import com.example.domain.scoring.ScoreEngine

class RepositoryModule(
    context: Context,
    database: AppDatabase,
    settingsDataStore: SettingsDataStore
) {
    val teamMapper = TeamMapper()
    val contestantMapper = ContestantMapper()
    val questionMapper = QuestionMapper()
    val axisMapper = AxisMapper()
    val dayMapper = DayMapper()
    val sessionAnswerMapper = SessionAnswerMapper()
    val scoreTransactionMapper = ScoreTransactionMapper()

    val teamRepository: TeamRepository = TeamRepositoryImpl(database.teamDao(), teamMapper)
    val contestantRepository: ContestantRepository = ContestantRepositoryImpl(
        db = database,
        contestantDao = database.contestantDao(),
        scoreDao = database.scoreTransactionDao(),
        mapper = contestantMapper
    )
    val dayRepository: DayRepository = DayRepositoryImpl(
        dayDao = database.dayDao(),
        sectionDao = database.sectionDao(),
        mapper = dayMapper
    )
    val axisRepository: AxisRepository = AxisRepositoryImpl(database.axisDao(), axisMapper)
    val questionRepository: QuestionRepository = QuestionRepositoryImpl(
        db = database,
        questionDao = database.questionDao(),
        axisDao = database.axisDao(),
        mapper = questionMapper,
        axisMapper = axisMapper
    )
    val scoreRepository: ScoreRepository = ScoreRepositoryImpl(
        transactionDao = database.scoreTransactionDao(),
        teamDao = database.teamDao(),
        mapper = scoreTransactionMapper
    )
    val settingsRepository: SettingsRepository = SettingsRepositoryImpl(settingsDataStore, database)

    val leaderboardRepository: LeaderboardRepository = LeaderboardRepositoryImpl(
        teamDao = database.teamDao(),
        contestantDao = database.contestantDao(),
        sessionDao = database.sessionAnswerDao(),
        txDao = database.scoreTransactionDao(),
        sectionDao = database.sectionDao(),
        teamMapper = teamMapper,
        contestantMapper = contestantMapper
    )

    private val pdfExporter = PdfExporter(context)
    private val excelExporter = ExcelExporter(context)
    private val backupManager = DatabaseBackupManager(context, database)

    val exportRepository: ExportRepository = ExportRepositoryImpl(
        context = context,
        teamDao = database.teamDao(),
        contestantDao = database.contestantDao(),
        scoreTransactionDao = database.scoreTransactionDao(),
        pdfExporter = pdfExporter,
        excelExporter = excelExporter,
        teamMapper = teamMapper,
        contestantMapper = contestantMapper,
        txMapper = scoreTransactionMapper
    )

    val backupRepository: BackupRepository = BackupRepositoryImpl(
        context = context,
        manager = backupManager
    )

    val scoreEngine: ScoreEngine = ScoreEngineImpl(
        db = database,
        scoreDao = database.scoreTransactionDao(),
        teamDao = database.teamDao(),
        contestantDao = database.contestantDao(),
        transferDao = database.transferDao(),
        mapper = scoreTransactionMapper
    )

    val sessionRepository: SessionRepository = SessionRepositoryImpl(
        db = database,
        sessionAnswerDao = database.sessionAnswerDao(),
        orderSubmissionDao = database.orderSubmissionDao(),
        scoreTransactionDao = database.scoreTransactionDao(),
        scoreEngine = scoreEngine,
        mapper = sessionAnswerMapper,
        questionDao = database.questionDao(),
        transferDao = database.transferDao()
    )

    val questionParsers: Set<QuestionParser> = setOf(
        CsvQuestionParser(),
        JsonQuestionParser()
    )
}
