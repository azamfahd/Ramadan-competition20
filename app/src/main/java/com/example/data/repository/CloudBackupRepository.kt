package com.example.data.repository

import androidx.annotation.Keep
import com.example.R
import com.example.data.local.dao.CloudBackupDao
import com.example.data.local.dao.LocalDatabaseSnapshot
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
import com.example.data.preferences.CloudBackupPrefsState
import com.example.data.preferences.LocalCloudBackupPrefs
import com.example.data.preferences.SettingsDataStore
import com.example.data.remote.FirestoreRestClient
import com.example.data.remote.FirestoreRestException
import com.example.data.remote.OperationType
import com.example.data.remote.handleFirestoreError
import com.example.domain.model.AppSettings
import com.example.domain.model.ThemeMode
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Source
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout

@Keep
data class CloudBackupSummary(
    val userId: String = "",
    val email: String = "",
    val competitionName: String = "",
    val organizerName: String = "",
    val hijriYear: String = "",
    val deviceModel: String = "",
    val teamsCount: Int = 0,
    val contestantsCount: Int = 0,
    val questionsCount: Int = 0,
    val daysCount: Int = 0,
    val answersCount: Int = 0,
    val sliceCount: Int = 0,
    val schemaVersion: Int = 7,
    val updatedAtMillis: Long? = null,
    val createdAtMillis: Long? = null
) {
    fun shortLabel(): String =
        "$teamsCount فرق • $contestantsCount متسابق • $questionsCount سؤال • $answersCount إجابة"
}

internal data class EncodedBackupSlice(
    val sliceId: String,
    val sliceIndex: Int,
    val tableName: String,
    val items: List<Map<String, Any>>
)

internal object CloudBackupCodec {
    const val CURRENT_SCHEMA_VERSION = 7
    const val MAX_ITEMS_PER_SLICE = 100

    const val TABLE_TEAMS = "teams"
    const val TABLE_CONTESTANTS = "contestants"
    const val TABLE_SECTIONS = "sections"
    const val TABLE_AXES = "axes"
    const val TABLE_DAYS = "days"
    const val TABLE_QUESTIONS = "questions"
    const val TABLE_SESSION_ANSWERS = "session_answers"
    const val TABLE_SCORE_TRANSACTIONS = "score_transactions"
    const val TABLE_TRANSFERS = "transfers"
    const val TABLE_ORDER_SUBMISSIONS = "order_submissions"
    const val TABLE_QUESTION_ASSIGNMENTS = "question_assignments"
    const val TABLE_AUDIT_LOGS = "audit_logs"

    fun encodeSettings(settings: AppSettings): Map<String, Any> = mapOf(
        "themeMode" to settings.themeMode.name,
        "isDarkTheme" to (settings.themeMode == ThemeMode.DARK || settings.isDarkTheme),
        "contestantCount" to settings.contestantCount.coerceIn(2, 30),
        "soundEnabled" to settings.soundEnabled,
        "defaultTimerSeconds" to settings.defaultTimerSeconds.coerceIn(5, 600),
        "competitionName" to settings.competitionName.ifBlank { "المسابقة الرمضانية" }.take(120),
        "organizerName" to settings.organizerName.ifBlank { "حمزة الفهيدي" }.take(120),
        "hijriYear" to settings.hijriYear.ifBlank { "1447هـ" }.take(40)
    )

    fun decodeSettings(raw: Any?): AppSettings {
        val map = raw as? Map<*, *> ?: return AppSettings()
        val mode = (map["themeMode"] as? String)?.let {
            runCatching { ThemeMode.valueOf(it) }.getOrNull()
        } ?: if (map["isDarkTheme"] as? Boolean == true) ThemeMode.DARK else ThemeMode.SYSTEM

        return AppSettings(
            themeMode = mode,
            isDarkTheme = mode == ThemeMode.DARK || (map["isDarkTheme"] as? Boolean == true),
            contestantCount = (map["contestantCount"] as? Number)?.toInt()?.coerceIn(2, 30) ?: 14,
            soundEnabled = map["soundEnabled"] as? Boolean ?: true,
            defaultTimerSeconds = (map["defaultTimerSeconds"] as? Number)?.toInt()?.coerceIn(5, 600) ?: 30,
            competitionName = (map["competitionName"] as? String).orEmpty().ifBlank { "المسابقة الرمضانية" }.take(120),
            organizerName = (map["organizerName"] as? String).orEmpty().ifBlank { "حمزة الفهيدي" }.take(120),
            hijriYear = (map["hijriYear"] as? String).orEmpty().ifBlank { "1447هـ" }.take(40)
        )
    }

    fun sliceIdForIndex(index: Int): String = "slice_%04d".format(index)

    fun encodeSnapshotToSlices(snapshot: LocalDatabaseSnapshot): List<EncodedBackupSlice> {
        val tablePairs: List<Pair<String, List<Map<String, Any>>>> = listOf(
            TABLE_TEAMS to snapshot.teams.map(::encodeTeam),
            TABLE_CONTESTANTS to snapshot.contestants.map(::encodeContestant),
            TABLE_SECTIONS to snapshot.sections.map(::encodeSection),
            TABLE_AXES to snapshot.axes.map(::encodeAxis),
            TABLE_DAYS to snapshot.days.map(::encodeDay),
            TABLE_QUESTIONS to snapshot.questions.map(::encodeQuestion),
            TABLE_SESSION_ANSWERS to snapshot.sessionAnswers.map(::encodeSessionAnswer),
            TABLE_SCORE_TRANSACTIONS to snapshot.scoreTransactions.map(::encodeScoreTransaction),
            TABLE_TRANSFERS to snapshot.transfers.map(::encodeTransfer),
            TABLE_ORDER_SUBMISSIONS to snapshot.orderSubmissions.map(::encodeOrderSubmission),
            TABLE_QUESTION_ASSIGNMENTS to snapshot.questionAssignments.map(::encodeQuestionAssignment),
            TABLE_AUDIT_LOGS to snapshot.auditLogs.map(::encodeAuditLog)
        )

        val slices = mutableListOf<EncodedBackupSlice>()
        var index = 0
        for ((tableName, rows) in tablePairs) {
            if (rows.isEmpty()) continue
            rows.chunked(MAX_ITEMS_PER_SLICE).forEach { chunk ->
                slices.add(
                    EncodedBackupSlice(
                        sliceId = sliceIdForIndex(index),
                        sliceIndex = index,
                        tableName = tableName,
                        items = chunk
                    )
                )
                index++
            }
        }
        return slices
    }

    fun decodeSnapshotFromSlices(sliceDocs: List<Map<String, Any?>>): LocalDatabaseSnapshot {
        val sortedSlices = sliceDocs.sortedBy { (it["sliceIndex"] as? Number)?.toInt() ?: Int.MAX_VALUE }
        val byTable = mutableMapOf<String, MutableList<Map<*, *>>>()
        for (doc in sortedSlices) {
            val table = doc["tableName"] as? String ?: continue
            val items = (doc["items"] as? List<*>)?.mapNotNull { it as? Map<*, *> }.orEmpty()
            if (items.isNotEmpty()) {
                byTable.getOrPut(table) { mutableListOf() }.addAll(items)
            }
        }

        val teams = byTable[TABLE_TEAMS].orEmpty().mapNotNull(::decodeTeam)
        val teamIds = teams.map { it.id }.toSet()

        val contestants = byTable[TABLE_CONTESTANTS].orEmpty()
            .mapNotNull(::decodeContestant)
            .filter { it.teamId in teamIds }
        val contestantIds = contestants.map { it.id }.toSet()

        val sections = byTable[TABLE_SECTIONS].orEmpty().mapNotNull(::decodeSection)
        val sectionIds = sections.map { it.id }.toSet()

        val axes = byTable[TABLE_AXES].orEmpty()
            .mapNotNull(::decodeAxis)
            .filter { it.sectionId in sectionIds }

        val days = byTable[TABLE_DAYS].orEmpty().mapNotNull(::decodeDay)
        val dayIds = days.map { it.id }.toSet()

        val questions = byTable[TABLE_QUESTIONS].orEmpty()
            .mapNotNull(::decodeQuestion)
            .filter { it.sectionId in sectionIds }
        val questionIds = questions.map { it.id }.toSet()

        val sessionAnswers = byTable[TABLE_SESSION_ANSWERS].orEmpty()
            .mapNotNull(::decodeSessionAnswer)
            .filter { it.dayId in dayIds && it.sectionId in sectionIds }

        val scoreTransactions = byTable[TABLE_SCORE_TRANSACTIONS].orEmpty()
            .mapNotNull(::decodeScoreTransaction)
            .filter { it.dayId in dayIds }
            .map { tx ->
                tx.copy(
                    teamId = tx.teamId?.takeIf { it in teamIds },
                    contestantId = tx.contestantId?.takeIf { it in contestantIds }
                )
            }

        val transfers = byTable[TABLE_TRANSFERS].orEmpty()
            .mapNotNull(::decodeTransfer)
            .filter { it.dayId in dayIds && it.fromTeamId in teamIds && it.toTeamId in teamIds }

        val orderSubmissions = byTable[TABLE_ORDER_SUBMISSIONS].orEmpty()
            .mapNotNull(::decodeOrderSubmission)
            .filter { it.dayId in dayIds && it.teamId in teamIds }

        val questionAssignments = byTable[TABLE_QUESTION_ASSIGNMENTS].orEmpty()
            .mapNotNull(::decodeQuestionAssignment)
            .filter { it.dayId in dayIds && it.sectionId in sectionIds && it.questionId in questionIds }

        val auditLogs = byTable[TABLE_AUDIT_LOGS].orEmpty().mapNotNull(::decodeAuditLog)

        return LocalDatabaseSnapshot(
            teams = teams,
            contestants = contestants,
            sections = sections,
            axes = axes,
            days = days,
            questions = questions,
            sessionAnswers = sessionAnswers,
            scoreTransactions = scoreTransactions,
            transfers = transfers,
            orderSubmissions = orderSubmissions,
            questionAssignments = questionAssignments,
            auditLogs = auditLogs
        )
    }

    private fun encodeTeam(e: TeamEntity): Map<String, Any> = mapOf(
        "id" to e.id,
        "name" to e.name,
        "color" to e.color,
        "totalPoints" to e.totalPoints
    )

    private fun decodeTeam(m: Map<*, *>): TeamEntity? {
        val id = (m["id"] as? Number)?.toInt() ?: return null
        val name = m["name"] as? String ?: return null
        return TeamEntity(
            id = id,
            name = name,
            color = (m["color"] as? String) ?: "#1565C0",
            totalPoints = (m["totalPoints"] as? Number)?.toInt() ?: 0
        )
    }

    private fun encodeContestant(e: ContestantEntity): Map<String, Any> = mapOf(
        "id" to e.id,
        "name" to e.name,
        "teamId" to e.teamId,
        "displayNumber" to e.displayNumber,
        "isLeader" to e.isLeader,
        "totalPoints" to e.totalPoints,
        "isActive" to e.isActive
    )

    private fun decodeContestant(m: Map<*, *>): ContestantEntity? {
        val id = (m["id"] as? Number)?.toInt() ?: return null
        val name = m["name"] as? String ?: return null
        val teamId = (m["teamId"] as? Number)?.toInt() ?: return null
        return ContestantEntity(
            id = id,
            name = name,
            teamId = teamId,
            displayNumber = (m["displayNumber"] as? Number)?.toInt() ?: 1,
            isLeader = m["isLeader"] as? Boolean ?: false,
            totalPoints = (m["totalPoints"] as? Number)?.toInt() ?: 0,
            isActive = m["isActive"] as? Boolean ?: true
        )
    }

    private fun encodeSection(e: SectionEntity): Map<String, Any> = mapOf(
        "id" to e.id,
        "name" to e.name,
        "description" to e.description,
        "type" to e.type,
        "sortOrder" to e.sortOrder,
        "isEnabled" to e.isEnabled,
        "participationMode" to e.participationMode,
        "correctPoints" to e.correctPoints,
        "wrongPenalty" to e.wrongPenalty,
        "guideText" to e.guideText,
        "requirementsText" to e.requirementsText
    )

    private fun decodeSection(m: Map<*, *>): SectionEntity? {
        val id = (m["id"] as? Number)?.toInt() ?: return null
        val name = m["name"] as? String ?: return null
        return SectionEntity(
            id = id,
            name = name,
            description = (m["description"] as? String).orEmpty(),
            type = (m["type"] as? String).orEmpty(),
            sortOrder = (m["sortOrder"] as? Number)?.toInt() ?: id,
            isEnabled = m["isEnabled"] as? Boolean ?: true,
            participationMode = (m["participationMode"] as? String).orEmpty().ifBlank { "COLLECTIVE" },
            correctPoints = (m["correctPoints"] as? Number)?.toInt() ?: 1,
            wrongPenalty = (m["wrongPenalty"] as? Number)?.toInt() ?: -1,
            guideText = (m["guideText"] as? String).orEmpty(),
            requirementsText = (m["requirementsText"] as? String).orEmpty()
        )
    }

    private fun encodeAxis(e: AxisEntity): Map<String, Any> = mapOf(
        "id" to e.id,
        "name" to e.name,
        "sectionId" to e.sectionId
    )

    private fun decodeAxis(m: Map<*, *>): AxisEntity? {
        val id = (m["id"] as? Number)?.toInt() ?: return null
        val name = m["name"] as? String ?: return null
        val sectionId = (m["sectionId"] as? Number)?.toInt() ?: return null
        return AxisEntity(id = id, name = name, sectionId = sectionId)
    }

    private fun encodeDay(e: DayEntity): Map<String, Any> = buildMap {
        put("id", e.id)
        put("title", e.title)
        put("status", e.status)
        put("currentSection", e.currentSection)
        e.sessionAxisId?.let { put("sessionAxisId", it) }
        e.startedAt?.let { put("startedAt", it) }
        e.finishedAt?.let { put("finishedAt", it) }
    }

    private fun decodeDay(m: Map<*, *>): DayEntity? {
        val id = (m["id"] as? Number)?.toInt() ?: return null
        val title = m["title"] as? String ?: return null
        return DayEntity(
            id = id,
            title = title,
            status = (m["status"] as? String).orEmpty().ifBlank { "pending" },
            currentSection = (m["currentSection"] as? Number)?.toInt() ?: 1,
            sessionAxisId = (m["sessionAxisId"] as? Number)?.toInt(),
            startedAt = (m["startedAt"] as? Number)?.toLong(),
            finishedAt = (m["finishedAt"] as? Number)?.toLong()
        )
    }

    private fun encodeQuestion(e: QuestionEntity): Map<String, Any> = buildMap {
        put("id", e.id)
        put("sectionId", e.sectionId)
        e.axisId?.let { put("axisId", it) }
        put("text", e.text)
        put("answer", e.answer)
        put("options", e.options)
        put("difficulty", e.difficulty)
        put("points", e.points)
        put("isUsed", e.isUsed)
        put("questionType", e.questionType)
        put("category", e.category)
        e.correctOptionIndex?.let { put("correctOptionIndex", it) }
        e.requiredLetter?.let { put("requiredLetter", it) }
        e.surahName?.let { put("surahName", it) }
        e.ayahNumber?.let { put("ayahNumber", it) }
        e.explanation?.let { put("explanation", it) }
        e.sourceReference?.let { put("sourceReference", it) }
        put("isArchived", e.isArchived)
    }

    private fun decodeQuestion(m: Map<*, *>): QuestionEntity? {
        val id = (m["id"] as? Number)?.toInt() ?: return null
        val sectionId = (m["sectionId"] as? Number)?.toInt() ?: return null
        val text = m["text"] as? String ?: return null
        val answer = m["answer"] as? String ?: ""
        val options = (m["options"] as? List<*>)?.mapNotNull { it as? String }.orEmpty()
        return QuestionEntity(
            id = id,
            sectionId = sectionId,
            axisId = (m["axisId"] as? Number)?.toInt(),
            text = text,
            answer = answer,
            options = options,
            difficulty = (m["difficulty"] as? Number)?.toInt() ?: 1,
            points = (m["points"] as? Number)?.toInt() ?: 1,
            isUsed = m["isUsed"] as? Boolean ?: false,
            questionType = (m["questionType"] as? String).orEmpty().ifBlank { "DIRECT" },
            category = (m["category"] as? String).orEmpty().ifBlank { "منوعات" },
            correctOptionIndex = (m["correctOptionIndex"] as? Number)?.toInt(),
            requiredLetter = m["requiredLetter"] as? String,
            surahName = m["surahName"] as? String,
            ayahNumber = m["ayahNumber"] as? String,
            explanation = m["explanation"] as? String,
            sourceReference = m["sourceReference"] as? String,
            isArchived = m["isArchived"] as? Boolean ?: false
        )
    }

    private fun encodeSessionAnswer(e: SessionAnswerEntity): Map<String, Any> = buildMap {
        put("id", e.id)
        put("dayId", e.dayId)
        put("sectionId", e.sectionId)
        put("questionId", e.questionId)
        e.teamId?.let { put("teamId", it) }
        e.contestantId?.let { put("contestantId", it) }
        put("isCorrect", e.isCorrect)
        put("pointsAwarded", e.pointsAwarded)
        put("createdAt", e.createdAt)
    }

    private fun decodeSessionAnswer(m: Map<*, *>): SessionAnswerEntity? {
        val id = (m["id"] as? Number)?.toLong() ?: return null
        val dayId = (m["dayId"] as? Number)?.toInt() ?: return null
        val sectionId = (m["sectionId"] as? Number)?.toInt() ?: return null
        val questionId = (m["questionId"] as? Number)?.toInt() ?: return null
        return SessionAnswerEntity(
            id = id,
            dayId = dayId,
            sectionId = sectionId,
            questionId = questionId,
            teamId = (m["teamId"] as? Number)?.toInt(),
            contestantId = (m["contestantId"] as? Number)?.toInt(),
            isCorrect = m["isCorrect"] as? Boolean ?: false,
            pointsAwarded = (m["pointsAwarded"] as? Number)?.toInt() ?: 0,
            createdAt = (m["createdAt"] as? Number)?.toLong() ?: 0L
        )
    }

    private fun encodeScoreTransaction(e: ScoreTransactionEntity): Map<String, Any> = buildMap {
        put("id", e.id)
        put("dayId", e.dayId)
        put("sectionId", e.sectionId)
        e.teamId?.let { put("teamId", it) }
        e.contestantId?.let { put("contestantId", it) }
        put("delta", e.delta)
        put("reason", e.reason)
        e.relatedAnswerId?.let { put("relatedAnswerId", it) }
        put("isReversed", e.isReversed)
        put("createdAt", e.createdAt)
    }

    private fun decodeScoreTransaction(m: Map<*, *>): ScoreTransactionEntity? {
        val id = (m["id"] as? Number)?.toLong() ?: return null
        val dayId = (m["dayId"] as? Number)?.toInt() ?: return null
        val sectionId = (m["sectionId"] as? Number)?.toInt() ?: return null
        return ScoreTransactionEntity(
            id = id,
            dayId = dayId,
            sectionId = sectionId,
            teamId = (m["teamId"] as? Number)?.toInt(),
            contestantId = (m["contestantId"] as? Number)?.toInt(),
            delta = (m["delta"] as? Number)?.toInt() ?: 0,
            reason = (m["reason"] as? String).orEmpty(),
            relatedAnswerId = (m["relatedAnswerId"] as? Number)?.toLong(),
            isReversed = m["isReversed"] as? Boolean ?: false,
            createdAt = (m["createdAt"] as? Number)?.toLong() ?: 0L
        )
    }

    private fun encodeTransfer(e: TransferEntity): Map<String, Any> = buildMap {
        put("id", e.id)
        put("dayId", e.dayId)
        put("sectionId", e.sectionId)
        put("fromTeamId", e.fromTeamId)
        put("toTeamId", e.toTeamId)
        put("points", e.points)
        put("reason", e.reason)
        e.relatedAnswerId?.let { put("relatedAnswerId", it) }
        put("createdAt", e.createdAt)
    }

    private fun decodeTransfer(m: Map<*, *>): TransferEntity? {
        val id = (m["id"] as? Number)?.toLong() ?: return null
        val dayId = (m["dayId"] as? Number)?.toInt() ?: return null
        val sectionId = (m["sectionId"] as? Number)?.toInt() ?: return null
        val fromTeamId = (m["fromTeamId"] as? Number)?.toInt() ?: return null
        val toTeamId = (m["toTeamId"] as? Number)?.toInt() ?: return null
        return TransferEntity(
            id = id,
            dayId = dayId,
            sectionId = sectionId,
            fromTeamId = fromTeamId,
            toTeamId = toTeamId,
            points = (m["points"] as? Number)?.toInt() ?: 0,
            reason = (m["reason"] as? String).orEmpty(),
            relatedAnswerId = (m["relatedAnswerId"] as? Number)?.toLong(),
            createdAt = (m["createdAt"] as? Number)?.toLong() ?: 0L
        )
    }

    private fun encodeOrderSubmission(e: OrderSubmissionEntity): Map<String, Any> = mapOf(
        "id" to e.id,
        "dayId" to e.dayId,
        "sectionId" to e.sectionId,
        "teamId" to e.teamId,
        "submittedOrder" to e.submittedOrder,
        "isCorrect" to e.isCorrect,
        "rank" to e.rank,
        "pointsAwarded" to e.pointsAwarded,
        "createdAt" to e.createdAt
    )

    private fun decodeOrderSubmission(m: Map<*, *>): OrderSubmissionEntity? {
        val id = (m["id"] as? Number)?.toLong() ?: return null
        val dayId = (m["dayId"] as? Number)?.toInt() ?: return null
        val sectionId = (m["sectionId"] as? Number)?.toInt() ?: return null
        val teamId = (m["teamId"] as? Number)?.toInt() ?: return null
        return OrderSubmissionEntity(
            id = id,
            dayId = dayId,
            sectionId = sectionId,
            teamId = teamId,
            submittedOrder = (m["submittedOrder"] as? List<*>)?.mapNotNull { it as? String }.orEmpty(),
            isCorrect = m["isCorrect"] as? Boolean ?: false,
            rank = (m["rank"] as? Number)?.toInt() ?: 0,
            pointsAwarded = (m["pointsAwarded"] as? Number)?.toInt() ?: 0,
            createdAt = (m["createdAt"] as? Number)?.toLong() ?: 0L
        )
    }

    private fun encodeQuestionAssignment(e: QuestionAssignmentEntity): Map<String, Any> = mapOf(
        "id" to e.id,
        "dayId" to e.dayId,
        "sectionId" to e.sectionId,
        "questionId" to e.questionId,
        "sequenceOrder" to e.sequenceOrder,
        "isReserve" to e.isReserve
    )

    private fun decodeQuestionAssignment(m: Map<*, *>): QuestionAssignmentEntity? {
        val id = (m["id"] as? Number)?.toLong() ?: return null
        val dayId = (m["dayId"] as? Number)?.toInt() ?: return null
        val sectionId = (m["sectionId"] as? Number)?.toInt() ?: return null
        val questionId = (m["questionId"] as? Number)?.toInt() ?: return null
        return QuestionAssignmentEntity(
            id = id,
            dayId = dayId,
            sectionId = sectionId,
            questionId = questionId,
            sequenceOrder = (m["sequenceOrder"] as? Number)?.toInt() ?: 0,
            isReserve = m["isReserve"] as? Boolean ?: false
        )
    }

    private fun encodeAuditLog(e: AuditLogEntity): Map<String, Any> = mapOf(
        "id" to e.id,
        "operation" to e.operation,
        "entityType" to e.entityType,
        "entityId" to e.entityId,
        "details" to e.details,
        "createdAt" to e.createdAt
    )

    private fun decodeAuditLog(m: Map<*, *>): AuditLogEntity? {
        val id = (m["id"] as? Number)?.toLong() ?: return null
        return AuditLogEntity(
            id = id,
            operation = (m["operation"] as? String).orEmpty(),
            entityType = (m["entityType"] as? String).orEmpty(),
            entityId = (m["entityId"] as? String).orEmpty(),
            details = (m["details"] as? String).orEmpty(),
            createdAt = (m["createdAt"] as? Number)?.toLong() ?: 0L
        )
    }
}

class CloudBackupRepository(
    private val db: FirebaseFirestore,
    private val cloudBackupDao: CloudBackupDao,
    private val settingsDataStore: SettingsDataStore,
    private val localCloudBackupPrefs: LocalCloudBackupPrefs,
    private val deviceModelProvider: () -> String
) {
    private val databaseId: String by lazy {
        runCatching {
            db.app.applicationContext.getString(R.string.firestore_database_id).trim()
        }.getOrDefault("ramadanquizrmdnqz").ifBlank { "ramadanquizrmdnqz" }
    }

    private val restClient: FirestoreRestClient by lazy {
        FirestoreRestClient.fromFirebaseApp(db.app, databaseId)
    }

    @Volatile
    private var sdkDegradedUntilMillis: Long = 0L

    private fun shouldPreferRestNow(): Boolean = System.currentTimeMillis() < sdkDegradedUntilMillis

    private fun markSdkTemporarilyDegraded() {
        sdkDegradedUntilMillis = System.currentTimeMillis() + SDK_DEGRADED_COOLDOWN_MS
    }

    private fun markSdkHealthy() {
        sdkDegradedUntilMillis = 0L
    }

    private fun shouldFallbackToRest(error: Throwable): Boolean {
        if (error is TimeoutCancellationException) return true
        val firestoreEx = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        return firestoreEx?.code == FirebaseFirestoreException.Code.UNAVAILABLE ||
            firestoreEx?.code == FirebaseFirestoreException.Code.DEADLINE_EXCEEDED ||
            firestoreEx?.code == FirebaseFirestoreException.Code.UNKNOWN
    }

    val prefsFlow: Flow<CloudBackupPrefsState> get() = localCloudBackupPrefs.prefsFlow

    suspend fun setAutoBackupEnabled(enabled: Boolean) {
        localCloudBackupPrefs.setAutoBackupEnabled(enabled)
    }

    private fun backupDocRef(uid: String) =
        db.collection(COLLECTION_USERS).document(uid)
            .collection(COLLECTION_BACKUPS).document(BACKUP_DOC_LATEST)

    private fun slicesCollectionRef(uid: String) =
        backupDocRef(uid).collection(COLLECTION_SLICES)

    private fun backupRelativePath(uid: String): String =
        "$COLLECTION_USERS/$uid/$COLLECTION_BACKUPS/$BACKUP_DOC_LATEST"

    private fun slicesRelativeCollectionPath(uid: String): String =
        "${backupRelativePath(uid)}/$COLLECTION_SLICES"

    suspend fun getCloudBackupSummary(user: FirebaseUser): Result<CloudBackupSummary?> =
        withContext(Dispatchers.IO) {
            runCatching {
                val uid = user.uid
                val rawDoc = fetchRawBackupDoc(uid) ?: return@runCatching null
                parseSummary(uid, rawDoc)
            }.onFailure { err ->
                if (err is CancellationException) throw err
                handleFirestoreError(err, OperationType.GET, backupRelativePath(user.uid))
            }
        }

    suspend fun uploadCloudBackup(user: FirebaseUser): Result<CloudBackupSummary> =
        withContext(Dispatchers.IO) {
            runCatching {
                val uid = user.uid
                val email = user.email.orEmpty().trim().lowercase().take(150)
                val snapshot = cloudBackupDao.readSnapshot()
                val settings = settingsDataStore.settingsFlow.first()
                val slices = CloudBackupCodec.encodeSnapshotToSlices(snapshot)
                val deviceModel = deviceModelProvider().trim().take(80).ifBlank { "Android Device" }

                val existingParent = fetchRawBackupDoc(uid)
                val existingSlices = listRawSliceDocs(uid)
                val existingSliceIds = existingSlices.map { it.first }.toSet()

                for (slice in slices) {
                    val slicePath = "${slicesRelativeCollectionPath(uid)}/${slice.sliceId}"
                    val sliceDocRef = slicesCollectionRef(uid).document(slice.sliceId)
                    if (slice.sliceId in existingSliceIds) {
                        val updates = mapOf<String, Any>(
                            "tableName" to slice.tableName,
                            "sliceIndex" to slice.sliceIndex,
                            "items" to slice.items,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                        updateDocumentWithFallback(
                            docRef = sliceDocRef,
                            relativePath = slicePath,
                            updates = updates
                        )
                    } else {
                        val payload = mapOf<String, Any>(
                            "userId" to uid,
                            "tableName" to slice.tableName,
                            "sliceIndex" to slice.sliceIndex,
                            "items" to slice.items,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                        setDocumentWithFallback(
                            docRef = sliceDocRef,
                            relativePath = slicePath,
                            fields = payload
                        )
                    }
                }

                val targetSliceIds = slices.map { it.sliceId }.toSet()
                for (oldSliceId in existingSliceIds) {
                    if (oldSliceId !in targetSliceIds) {
                        deleteDocumentWithFallback(
                            docRef = slicesCollectionRef(uid).document(oldSliceId),
                            relativePath = "${slicesRelativeCollectionPath(uid)}/$oldSliceId"
                        )
                    }
                }

                val settingsMap = CloudBackupCodec.encodeSettings(settings)
                val cleanCompName = (settingsMap["competitionName"] as String)
                val cleanOrgName = (settingsMap["organizerName"] as String)
                val cleanYear = (settingsMap["hijriYear"] as String)

                val parentDocRef = backupDocRef(uid)
                val parentPath = backupRelativePath(uid)
                if (existingParent != null) {
                    val updates = mapOf<String, Any>(
                        "email" to email,
                        "competitionName" to cleanCompName,
                        "organizerName" to cleanOrgName,
                        "hijriYear" to cleanYear,
                        "deviceModel" to deviceModel,
                        "teamsCount" to snapshot.teams.size,
                        "contestantsCount" to snapshot.contestants.size,
                        "questionsCount" to snapshot.questions.size,
                        "daysCount" to snapshot.days.size,
                        "answersCount" to snapshot.sessionAnswers.size,
                        "sliceCount" to slices.size,
                        "schemaVersion" to CloudBackupCodec.CURRENT_SCHEMA_VERSION,
                        "settings" to settingsMap,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                    updateDocumentWithFallback(parentDocRef, parentPath, updates)
                } else {
                    val payload = mapOf<String, Any>(
                        "userId" to uid,
                        "email" to email,
                        "competitionName" to cleanCompName,
                        "organizerName" to cleanOrgName,
                        "hijriYear" to cleanYear,
                        "deviceModel" to deviceModel,
                        "teamsCount" to snapshot.teams.size,
                        "contestantsCount" to snapshot.contestants.size,
                        "questionsCount" to snapshot.questions.size,
                        "daysCount" to snapshot.days.size,
                        "answersCount" to snapshot.sessionAnswers.size,
                        "sliceCount" to slices.size,
                        "schemaVersion" to CloudBackupCodec.CURRENT_SCHEMA_VERSION,
                        "settings" to settingsMap,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                    setDocumentWithFallback(parentDocRef, parentPath, payload)
                }

                val refreshed = fetchRawBackupDoc(uid)?.let { parseSummary(uid, it) }
                    ?: CloudBackupSummary(
                        userId = uid,
                        email = email,
                        competitionName = cleanCompName,
                        organizerName = cleanOrgName,
                        hijriYear = cleanYear,
                        deviceModel = deviceModel,
                        teamsCount = snapshot.teams.size,
                        contestantsCount = snapshot.contestants.size,
                        questionsCount = snapshot.questions.size,
                        daysCount = snapshot.days.size,
                        answersCount = snapshot.sessionAnswers.size,
                        sliceCount = slices.size,
                        schemaVersion = CloudBackupCodec.CURRENT_SCHEMA_VERSION,
                        updatedAtMillis = System.currentTimeMillis()
                    )

                localCloudBackupPrefs.recordSync(
                    uid = uid,
                    email = email,
                    summaryLabel = refreshed.shortLabel(),
                    syncedAtMillis = refreshed.updatedAtMillis ?: System.currentTimeMillis()
                )
                refreshed
            }.onFailure { err ->
                if (err is CancellationException) throw err
                handleFirestoreError(err, OperationType.WRITE, backupRelativePath(user.uid))
            }
        }

    suspend fun restoreCloudBackup(user: FirebaseUser): Result<CloudBackupSummary> =
        withContext(Dispatchers.IO) {
            runCatching {
                val uid = user.uid
                val parentMap = fetchRawBackupDoc(uid)
                    ?: throw IllegalStateException("لا توجد نسخة احتياطية سحابية محفوظة لهذا الحساب بعد.")
                val summary = parseSummary(uid, parentMap)

                val slicePairs = listRawSliceDocs(uid)
                if (summary.sliceCount > 0) {
                    val foundIndices = slicePairs
                        .mapNotNull { (_, fields) -> (fields["sliceIndex"] as? Number)?.toInt() }
                        .toSet()
                    val missing = (0 until summary.sliceCount).any { it !in foundIndices }
                    if (missing) {
                        throw IllegalStateException("بيانات النسخة السحابية غير مكتملة في الخادم. يرجى إعادة المحاولة.")
                    }
                }

                val snapshot = CloudBackupCodec.decodeSnapshotFromSlices(slicePairs.map { it.second })
                val restoredSettings = CloudBackupCodec.decodeSettings(parentMap["settings"])

                cloudBackupDao.replaceDatabaseSnapshot(snapshot)
                settingsDataStore.update { restoredSettings }

                localCloudBackupPrefs.recordSync(
                    uid = uid,
                    email = user.email.orEmpty().trim().lowercase(),
                    summaryLabel = summary.shortLabel(),
                    syncedAtMillis = System.currentTimeMillis()
                )
                summary
            }.onFailure { err ->
                if (err is CancellationException) throw err
                handleFirestoreError(err, OperationType.GET, backupRelativePath(user.uid))
            }
        }

    suspend fun deleteCloudBackup(user: FirebaseUser): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                val uid = user.uid
                val existingSlices = listRawSliceDocs(uid)
                for ((sliceId, _) in existingSlices) {
                    deleteDocumentWithFallback(
                        docRef = slicesCollectionRef(uid).document(sliceId),
                        relativePath = "${slicesRelativeCollectionPath(uid)}/$sliceId"
                    )
                }
                deleteDocumentWithFallback(
                    docRef = backupDocRef(uid),
                    relativePath = backupRelativePath(uid)
                )
                localCloudBackupPrefs.clearSyncHistory()
            }.onFailure { err ->
                if (err is CancellationException) throw err
                handleFirestoreError(err, OperationType.DELETE, backupRelativePath(user.uid))
            }
        }

    /**
     * Quiet periodic sync for signed-in Google users.
     * Safety invariant: if this install has never synced yet (`lastSyncedUid != user.uid`)
     * AND a cloud backup already exists on the server, we NEVER auto-overwrite it with
     * a newly installed local database — we let the user choose to restore first.
     */
    suspend fun syncIfAutoBackupDue(user: FirebaseUser): Result<CloudBackupSummary?> =
        withContext(Dispatchers.IO) {
            runCatching {
                val prefs = localCloudBackupPrefs.readCurrent()
                if (!prefs.autoBackupEnabled) return@runCatching null

                val now = System.currentTimeMillis()
                val sameAccountSyncedRecently =
                    prefs.lastSyncedUid == user.uid &&
                        (now - prefs.lastSyncedAtMillis) < AUTO_BACKUP_MIN_INTERVAL_MS
                if (sameAccountSyncedRecently) return@runCatching null

                if (prefs.lastSyncedUid != user.uid) {
                    val existingRemote = fetchRawBackupDoc(user.uid)
                    if (existingRemote != null) {
                        return@runCatching null
                    }
                }

                uploadCloudBackup(user).getOrThrow()
            }
        }

    private suspend fun fetchRawBackupDoc(uid: String): Map<String, Any?>? {
        val path = backupRelativePath(uid)
        if (!shouldPreferRestNow()) {
            try {
                val snap = withTimeout(SDK_TIMEOUT_MS) {
                    backupDocRef(uid).get(Source.SERVER).await()
                }
                markSdkHealthy()
                if (!snap.exists()) return null
                return snap.getData(DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            } catch (ce: CancellationException) {
                if (ce !is TimeoutCancellationException) throw ce
                markSdkTemporarilyDegraded()
            } catch (e: Exception) {
                if (!shouldFallbackToRest(e)) throw e
                markSdkTemporarilyDegraded()
            }
        }
        return restClient.getRawDocument(path)
    }

    private suspend fun listRawSliceDocs(uid: String): List<Pair<String, Map<String, Any?>>> {
        val path = slicesRelativeCollectionPath(uid)
        if (!shouldPreferRestNow()) {
            try {
                val snap = withTimeout(SDK_TIMEOUT_MS) {
                    slicesCollectionRef(uid).get(Source.SERVER).await()
                }
                markSdkHealthy()
                return snap.documents.map { doc ->
                    doc.id to doc.getData(DocumentSnapshot.ServerTimestampBehavior.ESTIMATE).orEmpty()
                }
            } catch (ce: CancellationException) {
                if (ce !is TimeoutCancellationException) throw ce
                markSdkTemporarilyDegraded()
            } catch (e: Exception) {
                if (!shouldFallbackToRest(e)) throw e
                markSdkTemporarilyDegraded()
            }
        }
        return restClient.listRawDocuments(path)
    }

    private suspend fun setDocumentWithFallback(
        docRef: com.google.firebase.firestore.DocumentReference,
        relativePath: String,
        fields: Map<String, Any>
    ) {
        if (!shouldPreferRestNow()) {
            try {
                withTimeout(SDK_TIMEOUT_MS) {
                    docRef.set(fields).await()
                }
                markSdkHealthy()
                return
            } catch (ce: CancellationException) {
                if (ce !is TimeoutCancellationException) throw ce
                markSdkTemporarilyDegraded()
            } catch (e: Exception) {
                if (!shouldFallbackToRest(e)) throw e
                markSdkTemporarilyDegraded()
            }
        }
        restClient.commitSetRawDocument(relativePath, fields, requireNotExists = false)
    }

    private suspend fun updateDocumentWithFallback(
        docRef: com.google.firebase.firestore.DocumentReference,
        relativePath: String,
        updates: Map<String, Any>
    ) {
        if (!shouldPreferRestNow()) {
            try {
                withTimeout(SDK_TIMEOUT_MS) {
                    docRef.update(updates).await()
                }
                markSdkHealthy()
                return
            } catch (ce: CancellationException) {
                if (ce !is TimeoutCancellationException) throw ce
                markSdkTemporarilyDegraded()
            } catch (e: Exception) {
                if (!shouldFallbackToRest(e)) throw e
                markSdkTemporarilyDegraded()
            }
        }
        restClient.commitUpdateRawDocument(relativePath, updates)
    }

    private suspend fun deleteDocumentWithFallback(
        docRef: com.google.firebase.firestore.DocumentReference,
        relativePath: String
    ) {
        if (!shouldPreferRestNow()) {
            try {
                withTimeout(SDK_TIMEOUT_MS) {
                    docRef.delete().await()
                }
                markSdkHealthy()
                return
            } catch (ce: CancellationException) {
                if (ce !is TimeoutCancellationException) throw ce
                markSdkTemporarilyDegraded()
            } catch (e: Exception) {
                if (!shouldFallbackToRest(e)) throw e
                markSdkTemporarilyDegraded()
            }
        }
        restClient.deleteRawDocument(relativePath)
    }

    private fun parseSummary(uid: String, raw: Map<String, Any?>): CloudBackupSummary {
        fun tsMillis(key: String): Long? = when (val v = raw[key]) {
            is Timestamp -> v.toDate().time
            is java.util.Date -> v.time
            is Number -> v.toLong()
            else -> null
        }

        return CloudBackupSummary(
            userId = (raw["userId"] as? String).orEmpty().ifBlank { uid },
            email = (raw["email"] as? String).orEmpty(),
            competitionName = (raw["competitionName"] as? String).orEmpty(),
            organizerName = (raw["organizerName"] as? String).orEmpty(),
            hijriYear = (raw["hijriYear"] as? String).orEmpty(),
            deviceModel = (raw["deviceModel"] as? String).orEmpty(),
            teamsCount = (raw["teamsCount"] as? Number)?.toInt() ?: 0,
            contestantsCount = (raw["contestantsCount"] as? Number)?.toInt() ?: 0,
            questionsCount = (raw["questionsCount"] as? Number)?.toInt() ?: 0,
            daysCount = (raw["daysCount"] as? Number)?.toInt() ?: 0,
            answersCount = (raw["answersCount"] as? Number)?.toInt() ?: 0,
            sliceCount = (raw["sliceCount"] as? Number)?.toInt() ?: 0,
            schemaVersion = (raw["schemaVersion"] as? Number)?.toInt() ?: CloudBackupCodec.CURRENT_SCHEMA_VERSION,
            updatedAtMillis = tsMillis("updatedAt"),
            createdAtMillis = tsMillis("createdAt")
        )
    }

    fun readableErrorMessage(error: Throwable?): String {
        val restEx = generateSequence(error) { it.cause }
            .filterIsInstance<FirestoreRestException>()
            .firstOrNull()
        if (restEx != null) {
            return when {
                restEx.httpCode == 403 || restEx.status.equals("PERMISSION_DENIED", ignoreCase = true) ->
                    "تعذر الوصول إلى النسخ السحابي: تأكد من ربط نفس حساب جوجل أو صلاحيات قاعدة البيانات."
                restEx.httpCode == 401 ->
                    "يرجى إعادة تسجيل الدخول بحساب جوجل لإتمام المزامنة السحابية."
                else -> restEx.message.ifBlank { "حدث خطأ في الاتصال بالخادم السحابي." }
            }
        }
        val fEx = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (fEx != null) {
            return when (fEx.code) {
                FirebaseFirestoreException.Code.PERMISSION_DENIED ->
                    "تعذر الوصول إلى النسخ السحابي لهذا الحساب."
                FirebaseFirestoreException.Code.UNAVAILABLE,
                FirebaseFirestoreException.Code.DEADLINE_EXCEEDED ->
                    "تعذر الاتصال بالسحابة حالياً. تحقق من الإنترنت وحاول مجدداً."
                FirebaseFirestoreException.Code.UNAUTHENTICATED ->
                    "يرجى تسجيل الدخول بحساب جوجل أولاً."
                else -> fEx.localizedMessage ?: "حدث خطأ غير متوقع في السحابة."
            }
        }
        return error?.localizedMessage ?: "حدث خطأ غير متوقع أثناء العملية السحابية."
    }

    companion object {
        private const val COLLECTION_USERS = "users"
        private const val COLLECTION_BACKUPS = "backups"
        private const val BACKUP_DOC_LATEST = "latest"
        private const val COLLECTION_SLICES = "slices"
        private const val SDK_TIMEOUT_MS = 5_000L
        private const val SDK_DEGRADED_COOLDOWN_MS = 45_000L
        private const val AUTO_BACKUP_MIN_INTERVAL_MS = 10 * 60 * 1000L
    }
}
