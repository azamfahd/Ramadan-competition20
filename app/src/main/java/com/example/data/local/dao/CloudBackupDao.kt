package com.example.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import com.example.data.local.entity.AuditLogEntity
import com.example.data.local.entity.AxisEntity
import com.example.data.local.entity.ContestantEntity
import com.example.data.local.entity.DayEntity
import com.example.data.local.entity.OrderSubmissionEntity
import com.example.data.local.entity.QuestionAssignmentEntity
import com.example.data.local.entity.QuestionEntity
import com.example.data.local.entity.ScoreTransactionEntity
import com.example.data.local.entity.SectionEntity
import com.example.data.local.entity.SessionAnswerEntity
import com.example.data.local.entity.TeamEntity
import com.example.data.local.entity.TransferEntity

data class LocalDatabaseSnapshot(
    val teams: List<TeamEntity>,
    val contestants: List<ContestantEntity>,
    val sections: List<SectionEntity>,
    val axes: List<AxisEntity>,
    val days: List<DayEntity>,
    val questions: List<QuestionEntity>,
    val sessionAnswers: List<SessionAnswerEntity>,
    val scoreTransactions: List<ScoreTransactionEntity>,
    val transfers: List<TransferEntity>,
    val orderSubmissions: List<OrderSubmissionEntity>,
    val questionAssignments: List<QuestionAssignmentEntity>,
    val auditLogs: List<AuditLogEntity>
)

@Dao
interface CloudBackupDao {
    @Query("SELECT * FROM teams ORDER BY id ASC")
    suspend fun getAllTeams(): List<TeamEntity>

    @Query("SELECT * FROM contestants ORDER BY id ASC")
    suspend fun getAllContestants(): List<ContestantEntity>

    @Query("SELECT * FROM sections ORDER BY id ASC")
    suspend fun getAllSections(): List<SectionEntity>

    @Query("SELECT * FROM axes ORDER BY id ASC")
    suspend fun getAllAxes(): List<AxisEntity>

    @Query("SELECT * FROM days ORDER BY id ASC")
    suspend fun getAllDays(): List<DayEntity>

    @Query("SELECT * FROM questions ORDER BY id ASC")
    suspend fun getAllQuestions(): List<QuestionEntity>

    @Query("SELECT * FROM session_answers ORDER BY id ASC")
    suspend fun getAllSessionAnswers(): List<SessionAnswerEntity>

    @Query("SELECT * FROM score_transactions ORDER BY id ASC")
    suspend fun getAllScoreTransactions(): List<ScoreTransactionEntity>

    @Query("SELECT * FROM transfers ORDER BY id ASC")
    suspend fun getAllTransfers(): List<TransferEntity>

    @Query("SELECT * FROM order_submissions ORDER BY id ASC")
    suspend fun getAllOrderSubmissions(): List<OrderSubmissionEntity>

    @Query("SELECT * FROM question_assignments ORDER BY id ASC")
    suspend fun getAllQuestionAssignments(): List<QuestionAssignmentEntity>

    @Query("SELECT * FROM audit_logs ORDER BY id ASC")
    suspend fun getAllAuditLogs(): List<AuditLogEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTeams(items: List<TeamEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertContestants(items: List<ContestantEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSections(items: List<SectionEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAxes(items: List<AxisEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDays(items: List<DayEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertQuestions(items: List<QuestionEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSessionAnswers(items: List<SessionAnswerEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertScoreTransactions(items: List<ScoreTransactionEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTransfers(items: List<TransferEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOrderSubmissions(items: List<OrderSubmissionEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertQuestionAssignments(items: List<QuestionAssignmentEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAuditLogs(items: List<AuditLogEntity>)

    @Query("DELETE FROM audit_logs")
    suspend fun clearAuditLogs()

    @Query("DELETE FROM question_assignments")
    suspend fun clearQuestionAssignments()

    @Query("DELETE FROM order_submissions")
    suspend fun clearOrderSubmissions()

    @Query("DELETE FROM transfers")
    suspend fun clearTransfers()

    @Query("DELETE FROM score_transactions")
    suspend fun clearScoreTransactions()

    @Query("DELETE FROM session_answers")
    suspend fun clearSessionAnswers()

    @Query("DELETE FROM questions")
    suspend fun clearQuestions()

    @Query("DELETE FROM axes")
    suspend fun clearAxes()

    @Query("DELETE FROM contestants")
    suspend fun clearContestants()

    @Query("DELETE FROM days")
    suspend fun clearDays()

    @Query("DELETE FROM sections")
    suspend fun clearSections()

    @Query("DELETE FROM teams")
    suspend fun clearTeams()

    @Transaction
    suspend fun readSnapshot(): LocalDatabaseSnapshot = LocalDatabaseSnapshot(
        teams = getAllTeams(),
        contestants = getAllContestants(),
        sections = getAllSections(),
        axes = getAllAxes(),
        days = getAllDays(),
        questions = getAllQuestions(),
        sessionAnswers = getAllSessionAnswers(),
        scoreTransactions = getAllScoreTransactions(),
        transfers = getAllTransfers(),
        orderSubmissions = getAllOrderSubmissions(),
        questionAssignments = getAllQuestionAssignments(),
        auditLogs = getAllAuditLogs()
    )

    @Transaction
    suspend fun replaceDatabaseSnapshot(snapshot: LocalDatabaseSnapshot) {
        // Delete child tables first to satisfy all foreign key constraints cleanly.
        clearAuditLogs()
        clearQuestionAssignments()
        clearOrderSubmissions()
        clearTransfers()
        clearScoreTransactions()
        clearSessionAnswers()
        clearQuestions()
        clearAxes()
        clearContestants()
        clearDays()
        clearSections()
        clearTeams()

        // Insert parent tables first, then dependent child tables.
        if (snapshot.teams.isNotEmpty()) insertTeams(snapshot.teams)
        if (snapshot.contestants.isNotEmpty()) insertContestants(snapshot.contestants)
        if (snapshot.sections.isNotEmpty()) insertSections(snapshot.sections)
        if (snapshot.axes.isNotEmpty()) insertAxes(snapshot.axes)
        if (snapshot.days.isNotEmpty()) insertDays(snapshot.days)
        if (snapshot.questions.isNotEmpty()) insertQuestions(snapshot.questions)
        if (snapshot.sessionAnswers.isNotEmpty()) insertSessionAnswers(snapshot.sessionAnswers)
        if (snapshot.scoreTransactions.isNotEmpty()) insertScoreTransactions(snapshot.scoreTransactions)
        if (snapshot.transfers.isNotEmpty()) insertTransfers(snapshot.transfers)
        if (snapshot.orderSubmissions.isNotEmpty()) insertOrderSubmissions(snapshot.orderSubmissions)
        if (snapshot.questionAssignments.isNotEmpty()) insertQuestionAssignments(snapshot.questionAssignments)
        if (snapshot.auditLogs.isNotEmpty()) insertAuditLogs(snapshot.auditLogs)
    }
}
