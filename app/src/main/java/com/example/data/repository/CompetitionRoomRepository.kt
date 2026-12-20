package com.example.data.repository

import com.example.data.remote.ArabicErrorMapper
import com.example.data.remote.OperationType
import com.example.data.remote.handleFirestoreError
import com.example.domain.model.BroadcastLinkParser
import com.example.domain.model.CommitteeAction
import com.example.domain.model.CommitteeActionStatus
import com.example.domain.model.CommitteeActionType
import com.example.domain.model.CommitteeMember
import com.example.domain.model.CommitteePermissions
import com.example.domain.model.CommitteeSessionInfo
import com.example.domain.model.CompetitionRoom
import com.example.domain.model.LiveBroadcastState
import com.example.domain.model.LiveTeamScore
import com.example.domain.model.ParsedBroadcastLink
import com.example.domain.model.RoomSecurityCrypto
import com.example.domain.model.RoomStatus
import com.example.presentation.screens.display.AudienceDisplaySnapshot
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeout
import java.util.UUID

sealed interface CommitteeJoinResult {
    data class Success(val session: CommitteeSessionInfo) : CommitteeJoinResult
    data class Error(val message: String) : CommitteeJoinResult
}

class CompetitionRoomRepository(
    private val db: FirebaseFirestore
) {
    private val roomsCol get() = db.collection("competition_rooms")

    private companion object {
        const val FIRESTORE_TIMEOUT_MS = 12_000L
        const val LIVE_PUBLISH_TIMEOUT_MS = 8_000L
    }

    suspend fun createRoom(
        managerUid: String,
        managerName: String,
        competitionName: String,
        organizerName: String,
        lanBroadcastUrl: String = ""
    ): Result<CompetitionRoom> {
        val roomId = RoomSecurityCrypto.generateRoomId()
        val token = RoomSecurityCrypto.generateBroadcastToken()
        val cloudUrl = BroadcastLinkParser.buildCloudBroadcastUrl(roomId, token)
        val safeComp = competitionName.trim().ifBlank { "المسابقة الرمضانية" }.take(120)
        val safeManager = managerName.trim().ifBlank { "مدير المسابقة" }.take(80)
        val safeOrg = organizerName.trim().take(120)
        val safeLan = lanBroadcastUrl.trim().take(200)
        val path = "competition_rooms/$roomId"

        return try {
            val payload = hashMapOf<String, Any>(
                "roomId" to roomId,
                "managerUid" to managerUid,
                "managerName" to safeManager,
                "competitionName" to safeComp,
                "organizerName" to safeOrg,
                "broadcastToken" to token,
                "cloudBroadcastUrl" to cloudUrl,
                "lanBroadcastUrl" to safeLan,
                "isLive" to false,
                "status" to RoomStatus.ACTIVE.name,
                "suspensionReason" to "",
                "allowCommitteeJoin" to true,
                "committeeCount" to 0,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            withTimeout(FIRESTORE_TIMEOUT_MS) {
                roomsCol.document(roomId).set(payload).await()
                val liveInit = hashMapOf<String, Any>(
                    "roomId" to roomId,
                    "managerUid" to managerUid,
                    "competitionName" to safeComp,
                    "organizerName" to safeOrg,
                    "isLive" to false,
                    "dayId" to 1,
                    "sectionNumber" to 1,
                    "sectionName" to "بانتظار بدء البث",
                    "questionText" to "",
                    "questionType" to "DIRECT",
                    "options" to emptyList<String>(),
                    "requiredLetter" to "",
                    "surahHint" to "",
                    "showAnswer" to false,
                    "revealedAnswer" to "",
                    "timerSecondsLeft" to 0,
                    "timerRunning" to false,
                    "activeTeamName" to "",
                    "buzzerWinnerName" to "",
                    "teams" to emptyList<Map<String, Any>>(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                roomsCol.document(roomId).collection("live_state").document("current").set(liveInit).await()
            }
            Result.success(
                CompetitionRoom(
                    roomId = roomId,
                    managerUid = managerUid,
                    managerName = safeManager,
                    competitionName = safeComp,
                    organizerName = safeOrg,
                    broadcastToken = token,
                    cloudBroadcastUrl = cloudUrl,
                    lanBroadcastUrl = safeLan,
                    isLive = false,
                    status = RoomStatus.ACTIVE,
                    allowCommitteeJoin = true,
                    committeeCount = 0,
                    createdAtMillis = System.currentTimeMillis(),
                    updatedAtMillis = System.currentTimeMillis()
                )
            )
        } catch (e: TimeoutCancellationException) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateRoomBroadcastState(
        roomId: String,
        isLive: Boolean,
        lanBroadcastUrl: String? = null
    ): Result<Unit> {
        val path = "competition_rooms/$roomId"
        return try {
            val updates = hashMapOf<String, Any>(
                "isLive" to isLive,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (lanBroadcastUrl != null) {
                updates["lanBroadcastUrl"] = lanBroadcastUrl.trim().take(200)
            }
            withTimeout(FIRESTORE_TIMEOUT_MS) {
                roomsCol.document(roomId).update(updates).await()
                roomsCol.document(roomId).collection("live_state").document("current")
                    .set(
                        hashMapOf<String, Any>(
                            "isLive" to isLive,
                            "updatedAt" to FieldValue.serverTimestamp()
                        ),
                        SetOptions.merge()
                    ).await()
            }
            Result.success(Unit)
        } catch (e: TimeoutCancellationException) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateAllowCommitteeJoin(
        roomId: String,
        allowed: Boolean
    ): Result<Unit> {
        val path = "competition_rooms/$roomId"
        return try {
            withTimeout(FIRESTORE_TIMEOUT_MS) {
                roomsCol.document(roomId).update(
                    hashMapOf<String, Any>(
                        "allowCommitteeJoin" to allowed,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: TimeoutCancellationException) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun publishLiveSnapshot(
        roomId: String,
        managerUid: String,
        isLive: Boolean,
        snapshot: AudienceDisplaySnapshot,
        buzzerWinnerName: String? = null
    ): Result<Unit> {
        val path = "competition_rooms/$roomId/live_state/current"
        return try {
            val teamsList = snapshot.teams.take(10).map { t ->
                mapOf(
                    "id" to t.id,
                    "name" to t.name.take(80),
                    "color" to t.color.take(20),
                    "totalPoints" to t.totalPoints
                )
            }
            val safeShowAnswer = snapshot.showAnswer
            val safeRevealed = if (safeShowAnswer) snapshot.revealedAnswer.orEmpty().take(500) else ""
            val payload = hashMapOf<String, Any>(
                "roomId" to roomId,
                "managerUid" to managerUid,
                "competitionName" to snapshot.competitionName.take(120),
                "organizerName" to snapshot.organizerName.take(120),
                "isLive" to isLive,
                "dayId" to snapshot.dayId.coerceIn(1, 365),
                "sectionNumber" to snapshot.sectionNumber.coerceIn(1, 9),
                "sectionName" to snapshot.sectionName.take(100),
                "questionText" to snapshot.questionText.orEmpty().take(1000),
                "questionType" to snapshot.questionType.take(40),
                "options" to snapshot.options.take(8).map { it.take(200) },
                "requiredLetter" to snapshot.requiredLetter.orEmpty().take(20),
                "surahHint" to snapshot.surahHint.orEmpty().take(100),
                "showAnswer" to safeShowAnswer,
                "revealedAnswer" to safeRevealed,
                "timerSecondsLeft" to snapshot.timerSecondsLeft.coerceIn(0, 600),
                "timerRunning" to snapshot.timerRunning,
                "activeTeamName" to snapshot.activeTeamName.orEmpty().take(80),
                "buzzerWinnerName" to buzzerWinnerName.orEmpty().take(80),
                "teams" to teamsList,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            withTimeout(LIVE_PUBLISH_TIMEOUT_MS) {
                roomsCol.document(roomId).collection("live_state").document("current").set(payload).await()
            }
            Result.success(Unit)
        } catch (e: TimeoutCancellationException) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun upsertCommitteeMember(
        roomId: String,
        managerUid: String,
        displayName: String,
        rawPin: String,
        permissions: CommitteePermissions,
        isActive: Boolean = true,
        existingMember: CommitteeMember? = null
    ): Result<CommitteeMember> {
        val safeName = displayName.trim().take(80)
        if (safeName.isBlank()) return Result.failure(IllegalArgumentException("اسم عضو اللجنة مطلوب"))
        val cleanPin = rawPin.trim()
        if (existingMember == null) {
            RoomSecurityCrypto.validateStrongSixDigitPin(cleanPin)?.let { msg ->
                return Result.failure(IllegalArgumentException(msg))
            }
        }
        val memberId = existingMember?.memberId ?: RoomSecurityCrypto.deriveMemberId(roomId, safeName)
        val normName = RoomSecurityCrypto.normalizeMemberName(safeName)
        val salt: String
        val hash: String
        if (cleanPin.isNotBlank()) {
            RoomSecurityCrypto.validateStrongSixDigitPin(cleanPin)?.let { msg ->
                return Result.failure(IllegalArgumentException(msg))
            }
            salt = RoomSecurityCrypto.generateSalt()
            hash = RoomSecurityCrypto.hashPin(salt, cleanPin)
        } else {
            val prev = existingMember
                ?: return Result.failure(IllegalArgumentException("رمز PIN مطلوب عند إضافة عضو جديد"))
            salt = prev.pinSalt
            hash = prev.pinHash
        }
        val path = "competition_rooms/$roomId/committee_members/$memberId"
        return try {
            val payload = hashMapOf<String, Any>(
                "memberId" to memberId,
                "roomId" to roomId,
                "managerUid" to managerUid,
                "displayName" to safeName,
                "normalizedName" to normName,
                "pinSalt" to salt,
                "pinHash" to hash,
                "isActive" to isActive,
                "permissions" to permissions.toMap(),
                "createdAt" to (existingMember?.createdAtMillis?.let { Timestamp(it / 1000, ((it % 1000) * 1_000_000).toInt()) }
                    ?: FieldValue.serverTimestamp()),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            withTimeout(FIRESTORE_TIMEOUT_MS) {
                roomsCol.document(roomId).collection("committee_members").document(memberId).set(payload).await()
                refreshCommitteeCount(roomId)
            }
            Result.success(
                CommitteeMember(
                    memberId = memberId,
                    roomId = roomId,
                    managerUid = managerUid,
                    displayName = safeName,
                    normalizedName = normName,
                    pinSalt = salt,
                    pinHash = hash,
                    isActive = isActive,
                    permissions = permissions,
                    createdAtMillis = existingMember?.createdAtMillis ?: System.currentTimeMillis(),
                    updatedAtMillis = System.currentTimeMillis()
                )
            )
        } catch (e: TimeoutCancellationException) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun setCommitteeMemberActive(roomId: String, member: CommitteeMember, active: Boolean): Result<Unit> {
        return upsertCommitteeMember(
            roomId = roomId,
            managerUid = member.managerUid,
            displayName = member.displayName,
            rawPin = "",
            permissions = member.permissions,
            isActive = active,
            existingMember = member
        ).map { }
    }

    suspend fun deleteCommitteeMember(roomId: String, memberId: String): Result<Unit> {
        val path = "competition_rooms/$roomId/committee_members/$memberId"
        return try {
            withTimeout(FIRESTORE_TIMEOUT_MS) {
                roomsCol.document(roomId).collection("committee_members").document(memberId).delete().await()
                refreshCommitteeCount(roomId)
            }
            Result.success(Unit)
        } catch (e: TimeoutCancellationException) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    private suspend fun refreshCommitteeCount(roomId: String) {
        runCatching {
            withTimeout(FIRESTORE_TIMEOUT_MS) {
                val count = roomsCol.document(roomId).collection("committee_members").get().await().size()
                roomsCol.document(roomId).update(
                    hashMapOf<String, Any>(
                        "committeeCount" to count.coerceIn(0, 100),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
        }
    }

    suspend fun getRoom(roomId: String): Result<CompetitionRoom?> {
        val cleanId = roomId.trim().uppercase()
        val path = "competition_rooms/$cleanId"
        return try {
            val snap = withTimeout(FIRESTORE_TIMEOUT_MS) {
                roomsCol.document(cleanId).get().await()
            }
            if (!snap.exists()) Result.success(null) else Result.success(snap.toCompetitionRoom())
        } catch (e: TimeoutCancellationException) {
            handleFirestoreError(e, OperationType.GET, path)
            Result.failure(e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, path)
            Result.failure(e)
        }
    }

    fun observeRoom(roomId: String): Flow<CompetitionRoom?> = callbackFlow {
        val cleanId = roomId.trim().uppercase()
        if (cleanId.isBlank()) {
            trySend(null)
            close()
            return@callbackFlow
        }
        val reg = roomsCol.document(cleanId).addSnapshotListener { snap, err ->
            if (err != null) {
                handleFirestoreError(err, OperationType.GET, "competition_rooms/$cleanId")
                close(err)
                return@addSnapshotListener
            }
            trySend(snap?.takeIf { it.exists() }?.toCompetitionRoom())
        }
        awaitClose { reg.remove() }
    }

    fun observeLiveState(roomId: String): Flow<LiveBroadcastState?> = callbackFlow {
        val cleanId = roomId.trim().uppercase()
        if (cleanId.isBlank()) {
            trySend(null)
            close()
            return@callbackFlow
        }
        val reg = roomsCol.document(cleanId)
            .collection("live_state")
            .document("current")
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    handleFirestoreError(err, OperationType.GET, "competition_rooms/$cleanId/live_state/current")
                    close(err)
                    return@addSnapshotListener
                }
                trySend(snap?.takeIf { it.exists() }?.toLiveBroadcastState())
            }
        awaitClose { reg.remove() }
    }

    fun observeCommitteeMembers(roomId: String): Flow<List<CommitteeMember>> = callbackFlow {
        val cleanId = roomId.trim().uppercase()
        if (cleanId.isBlank()) {
            trySend(emptyList())
            close()
            return@callbackFlow
        }
        val reg = roomsCol.document(cleanId)
            .collection("committee_members")
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    handleFirestoreError(err, OperationType.LIST, "competition_rooms/$cleanId/committee_members")
                    trySend(emptyList())
                    return@addSnapshotListener
                }
                val list = snap?.documents.orEmpty().mapNotNull { it.toCommitteeMember() }
                    .sortedBy { it.displayName }
                trySend(list)
            }
        awaitClose { reg.remove() }
    }

    fun observePendingActions(roomId: String): Flow<List<CommitteeAction>> = callbackFlow {
        val cleanId = roomId.trim().uppercase()
        if (cleanId.isBlank()) {
            trySend(emptyList())
            close()
            return@callbackFlow
        }
        val reg = roomsCol.document(cleanId)
            .collection("committee_actions")
            .orderBy("createdAt", Query.Direction.ASCENDING)
            .limit(40)
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    handleFirestoreError(err, OperationType.LIST, "competition_rooms/$cleanId/committee_actions")
                    return@addSnapshotListener
                }
                val list = snap?.documents.orEmpty()
                    .mapNotNull { it.toCommitteeAction() }
                    .filter { it.status == CommitteeActionStatus.PENDING }
                trySend(list)
            }
        awaitClose { reg.remove() }
    }

    suspend fun updateActionStatus(
        roomId: String,
        actionId: String,
        status: CommitteeActionStatus
    ): Result<Unit> {
        val path = "competition_rooms/$roomId/committee_actions/$actionId"
        return try {
            withTimeout(FIRESTORE_TIMEOUT_MS) {
                roomsCol.document(roomId).collection("committee_actions").document(actionId)
                    .update(
                        hashMapOf<String, Any>(
                            "status" to status.name,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
            }
            Result.success(Unit)
        } catch (e: TimeoutCancellationException) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun verifyAndJoinCommitteeCloud(
        roomIdInput: String,
        broadcastUrlInput: String,
        memberNameInput: String,
        pinInput: String
    ): CommitteeJoinResult {
        val roomId = roomIdInput.trim().uppercase()
        val rawUrl = broadcastUrlInput.trim()
        val memberName = memberNameInput.trim()
        val pin = pinInput.trim()

        if (!roomId.matches(Regex("^RQ-[A-Z0-9\\-]{3,36}$"))) {
            return CommitteeJoinResult.Error("معرف قاعدة البيانات غير صالح (مثال: RQ-7K4M-9X2P).")
        }
        if (rawUrl.isBlank()) {
            return CommitteeJoinResult.Error("يرجى إدخال رابط البث الصادر من مدير المسابقة.")
        }
        if (memberName.isBlank()) {
            return CommitteeJoinResult.Error("يرجى إدخال اسم عضو لجنة التحكيم.")
        }
        if (!pin.matches(Regex("^\\d{4,6}$"))) {
            return CommitteeJoinResult.Error("يرجى إدخال رمز PIN الشخصي (4 إلى 6 أرقام).")
        }

        val roomResult = getRoom(roomId)
        val room = roomResult.getOrElse { err ->
            return CommitteeJoinResult.Error(ArabicErrorMapper.describe(err))
        } ?: return CommitteeJoinResult.Error("لم يتم العثور على مسابقة بهذا المعرف ($roomId).")

        if (room.status == RoomStatus.SUSPENDED) {
            val reason = room.suspensionReason.ifBlank { "تم إيقاف هذه الغرفة من قِبل مالك البرنامج." }
            return CommitteeJoinResult.Error(reason)
        }
        if (room.status == RoomStatus.ENDED) {
            return CommitteeJoinResult.Error("انتهت هذه المسابقة ولم تعد متاحة للانضمام.")
        }
        if (!room.allowCommitteeJoin) {
            return CommitteeJoinResult.Error("أغلق مدير المسابقة انضمام أعضاء لجنة التحكيم مؤقتاً.")
        }

        // Verify broadcast token matches if link contains token
        val parsed = BroadcastLinkParser.parse(rawUrl)
        if (parsed is ParsedBroadcastLink.CloudRoom) {
            if (parsed.roomId != room.roomId) {
                return CommitteeJoinResult.Error("رابط البث المدخل لا يتطابق مع معرف قاعدة البيانات.")
            }
            if (parsed.token.isNotBlank() && parsed.token != room.broadcastToken) {
                return CommitteeJoinResult.Error("رمز رابط البث غير صحيح أو تم تجديده من المدير.")
            }
        } else if (parsed !is ParsedBroadcastLink.LocalLan) {
            return CommitteeJoinResult.Error("صيغة رابط البث غير صحيحة.")
        }

        val memberId = RoomSecurityCrypto.deriveMemberId(room.roomId, memberName)
        return try {
            val memSnap = withTimeout(FIRESTORE_TIMEOUT_MS) {
                roomsCol.document(room.roomId)
                    .collection("committee_members")
                    .document(memberId)
                    .get()
                    .await()
            }
            val member = memSnap.takeIf { it.exists() }?.toCommitteeMember()
                ?: return CommitteeJoinResult.Error("الاسم ($memberName) غير مسجّل في لجنة التحكيم لهذه المسابقة.")

            if (!member.isActive) {
                return CommitteeJoinResult.Error("تم تعطيل حساب العضو ($memberName) من قِبل مدير المسابقة.")
            }

            val computedHash = RoomSecurityCrypto.hashPin(member.pinSalt, pin)
            if (!computedHash.equals(member.pinHash, ignoreCase = true)) {
                return CommitteeJoinResult.Error("رمز التحقق (PIN) غير صحيح.")
            }

            CommitteeJoinResult.Success(
                CommitteeSessionInfo(
                    roomId = room.roomId,
                    broadcastUrl = rawUrl,
                    memberId = member.memberId,
                    displayName = member.displayName,
                    pinProof = computedHash,
                    isLanMode = false,
                    competitionName = room.competitionName,
                    permissions = member.permissions
                )
            )
        } catch (e: TimeoutCancellationException) {
            handleFirestoreError(e, OperationType.GET, "competition_rooms/${room.roomId}/committee_members/$memberId")
            CommitteeJoinResult.Error(ArabicErrorMapper.describe(e))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, "competition_rooms/${room.roomId}/committee_members/$memberId")
            CommitteeJoinResult.Error(ArabicErrorMapper.describe(e))
        }
    }

    suspend fun submitCommitteeAction(
        session: CommitteeSessionInfo,
        type: CommitteeActionType,
        targetTeamName: String = "",
        pointsDelta: Int = 0,
        note: String = ""
    ): Result<Unit> {
        val actionId = "act_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        val path = "competition_rooms/${session.roomId}/committee_actions/$actionId"
        return try {
            val payload = hashMapOf<String, Any>(
                "actionId" to actionId,
                "roomId" to session.roomId,
                "memberId" to session.memberId,
                "memberName" to session.displayName.take(80),
                "pinProof" to session.pinProof,
                "type" to type.name,
                "targetTeamName" to targetTeamName.take(80),
                "pointsDelta" to pointsDelta.coerceIn(-500, 500),
                "note" to note.take(200),
                "status" to CommitteeActionStatus.PENDING.name,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            withTimeout(FIRESTORE_TIMEOUT_MS) {
                roomsCol.document(session.roomId).collection("committee_actions").document(actionId)
                    .set(payload).await()
            }
            Result.success(Unit)
        } catch (e: TimeoutCancellationException) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    // ---------- Owner Oversight Operations ----------

    fun observeAllRoomsForOwner(): Flow<List<CompetitionRoom>> = callbackFlow {
        val reg = roomsCol.orderBy("updatedAt", Query.Direction.DESCENDING)
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    handleFirestoreError(err, OperationType.LIST, "competition_rooms")
                    close(err)
                    return@addSnapshotListener
                }
                val list = snap?.documents.orEmpty().mapNotNull { it.toCompetitionRoom() }
                trySend(list)
            }
        awaitClose { reg.remove() }
    }

    suspend fun ownerSetRoomStatus(
        roomId: String,
        status: RoomStatus,
        reason: String = "",
        forceStopLive: Boolean = false
    ): Result<Unit> {
        val path = "competition_rooms/$roomId"
        return try {
            val updates = hashMapOf<String, Any>(
                "status" to status.name,
                "suspensionReason" to reason.trim().take(300),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (forceStopLive || status == RoomStatus.SUSPENDED) {
                updates["isLive"] = false
            }
            if (status == RoomStatus.SUSPENDED) {
                updates["allowCommitteeJoin"] = false
            } else if (status == RoomStatus.ACTIVE) {
                updates["allowCommitteeJoin"] = true
            }
            withTimeout(FIRESTORE_TIMEOUT_MS) {
                roomsCol.document(roomId).update(updates).await()
                if (forceStopLive || status == RoomStatus.SUSPENDED) {
                    roomsCol.document(roomId).collection("live_state").document("current")
                        .set(
                            hashMapOf<String, Any>(
                                "isLive" to false,
                                "updatedAt" to FieldValue.serverTimestamp()
                            ),
                            SetOptions.merge()
                        ).await()
                }
            }
            Result.success(Unit)
        } catch (e: TimeoutCancellationException) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun ownerSuspendRoomsByManagerUids(
        managerUids: Collection<String>,
        reason: String = "تم إيقاف صلاحية مدير المسابقة من قِبل مالك البرنامج"
    ): Result<Int> {
        val uniqueUids = managerUids.map { it.trim() }.filter { it.isNotBlank() }.distinct()
        if (uniqueUids.isEmpty()) return Result.success(0)
        val cleanReason = reason.trim()
            .ifBlank { "تم إيقاف صلاحية مدير المسابقة من قِبل مالك البرنامج" }
            .take(300)
        val path = "competition_rooms"
        return try {
            var suspendedCount = 0
            withTimeout(FIRESTORE_TIMEOUT_MS) {
                for (uid in uniqueUids) {
                    val snap = roomsCol.whereEqualTo("managerUid", uid).get().await()
                    for (doc in snap.documents) {
                        val roomRef = doc.reference
                        roomRef.update(
                            hashMapOf<String, Any>(
                                "status" to RoomStatus.SUSPENDED.name,
                                "isLive" to false,
                                "allowCommitteeJoin" to false,
                                "suspensionReason" to cleanReason,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        ).await()
                        roomRef.collection("live_state").document("current")
                            .set(
                                hashMapOf<String, Any>(
                                    "isLive" to false,
                                    "updatedAt" to FieldValue.serverTimestamp()
                                ),
                                SetOptions.merge()
                            ).await()
                        suspendedCount++
                    }
                }
            }
            Result.success(suspendedCount)
        } catch (e: TimeoutCancellationException) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun ownerReactivateRoomsByManagerUids(
        managerUids: Collection<String>
    ): Result<Int> {
        val uniqueUids = managerUids.map { it.trim() }.filter { it.isNotBlank() }.distinct()
        if (uniqueUids.isEmpty()) return Result.success(0)
        val path = "competition_rooms"
        return try {
            var reactivatedCount = 0
            withTimeout(FIRESTORE_TIMEOUT_MS) {
                for (uid in uniqueUids) {
                    val snap = roomsCol.whereEqualTo("managerUid", uid).get().await()
                    for (doc in snap.documents) {
                        if (doc.getString("status") == RoomStatus.SUSPENDED.name) {
                            doc.reference.update(
                                hashMapOf<String, Any>(
                                    "status" to RoomStatus.ACTIVE.name,
                                    "isLive" to false,
                                    "allowCommitteeJoin" to true,
                                    "suspensionReason" to "",
                                    "updatedAt" to FieldValue.serverTimestamp()
                                )
                            ).await()
                            reactivatedCount++
                        }
                    }
                }
            }
            Result.success(reactivatedCount)
        } catch (e: TimeoutCancellationException) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun ownerRegenerateToken(roomId: String): Result<String> {
        val path = "competition_rooms/$roomId"
        val newToken = RoomSecurityCrypto.generateBroadcastToken()
        val newUrl = BroadcastLinkParser.buildCloudBroadcastUrl(roomId, newToken)
        return try {
            withTimeout(FIRESTORE_TIMEOUT_MS) {
                roomsCol.document(roomId).update(
                    hashMapOf<String, Any>(
                        "broadcastToken" to newToken,
                        "cloudBroadcastUrl" to newUrl,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(newUrl)
        } catch (e: TimeoutCancellationException) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    private fun DocumentSnapshot.toCompetitionRoom(): CompetitionRoom? {
        val id = getString("roomId") ?: id
        val managerUid = getString("managerUid") ?: return null
        return CompetitionRoom(
            roomId = id,
            managerUid = managerUid,
            managerName = getString("managerName").orEmpty(),
            competitionName = getString("competitionName").orEmpty(),
            organizerName = getString("organizerName").orEmpty(),
            broadcastToken = getString("broadcastToken").orEmpty(),
            cloudBroadcastUrl = getString("cloudBroadcastUrl").orEmpty(),
            lanBroadcastUrl = getString("lanBroadcastUrl").orEmpty(),
            isLive = getBoolean("isLive") ?: false,
            status = RoomStatus.fromCode(getString("status")),
            suspensionReason = getString("suspensionReason").orEmpty(),
            allowCommitteeJoin = getBoolean("allowCommitteeJoin") ?: true,
            committeeCount = (get("committeeCount") as? Number)?.toInt() ?: 0,
            createdAtMillis = getTimestamp("createdAt")?.toDate()?.time,
            updatedAtMillis = getTimestamp("updatedAt")?.toDate()?.time
        )
    }

    private fun DocumentSnapshot.toLiveBroadcastState(): LiveBroadcastState {
        val rawTeams = get("teams") as? List<*> ?: emptyList<Any>()
        val teams = rawTeams.mapNotNull { entry ->
            val m = entry as? Map<*, *> ?: return@mapNotNull null
            LiveTeamScore(
                id = (m["id"] as? Number)?.toInt() ?: 0,
                name = m["name"]?.toString().orEmpty(),
                color = m["color"]?.toString().orEmpty().ifBlank { "#0B5D41" },
                totalPoints = (m["totalPoints"] as? Number)?.toInt() ?: 0
            )
        }
        val rawOpts = get("options") as? List<*> ?: emptyList<Any>()
        return LiveBroadcastState(
            roomId = getString("roomId").orEmpty(),
            managerUid = getString("managerUid").orEmpty(),
            competitionName = getString("competitionName").orEmpty().ifBlank { "المسابقة الرمضانية" },
            organizerName = getString("organizerName").orEmpty(),
            isLive = getBoolean("isLive") ?: false,
            dayId = (get("dayId") as? Number)?.toInt() ?: 1,
            sectionNumber = (get("sectionNumber") as? Number)?.toInt() ?: 1,
            sectionName = getString("sectionName").orEmpty(),
            questionText = getString("questionText").orEmpty(),
            questionType = getString("questionType").orEmpty().ifBlank { "DIRECT" },
            options = rawOpts.mapNotNull { it?.toString() },
            requiredLetter = getString("requiredLetter").orEmpty(),
            surahHint = getString("surahHint").orEmpty(),
            showAnswer = getBoolean("showAnswer") ?: false,
            revealedAnswer = getString("revealedAnswer").orEmpty(),
            timerSecondsLeft = (get("timerSecondsLeft") as? Number)?.toInt() ?: 0,
            timerRunning = getBoolean("timerRunning") ?: false,
            activeTeamName = getString("activeTeamName").orEmpty(),
            buzzerWinnerName = getString("buzzerWinnerName").orEmpty(),
            teams = teams,
            updatedAtMillis = getTimestamp("updatedAt")?.toDate()?.time
        )
    }

    private fun DocumentSnapshot.toCommitteeMember(): CommitteeMember? {
        val mId = getString("memberId") ?: id
        val rId = getString("roomId") ?: return null
        return CommitteeMember(
            memberId = mId,
            roomId = rId,
            managerUid = getString("managerUid").orEmpty(),
            displayName = getString("displayName").orEmpty(),
            normalizedName = getString("normalizedName").orEmpty(),
            pinSalt = getString("pinSalt").orEmpty(),
            pinHash = getString("pinHash").orEmpty(),
            isActive = getBoolean("isActive") ?: true,
            permissions = CommitteePermissions.fromMap(get("permissions") as? Map<*, *>),
            createdAtMillis = getTimestamp("createdAt")?.toDate()?.time,
            updatedAtMillis = getTimestamp("updatedAt")?.toDate()?.time
        )
    }

    private fun DocumentSnapshot.toCommitteeAction(): CommitteeAction? {
        val type = CommitteeActionType.fromCode(getString("type")) ?: return null
        return CommitteeAction(
            actionId = getString("actionId") ?: id,
            roomId = getString("roomId").orEmpty(),
            memberId = getString("memberId").orEmpty(),
            memberName = getString("memberName").orEmpty(),
            pinProof = getString("pinProof").orEmpty(),
            type = type,
            targetTeamName = getString("targetTeamName").orEmpty(),
            pointsDelta = (get("pointsDelta") as? Number)?.toInt() ?: 0,
            note = getString("note").orEmpty(),
            status = CommitteeActionStatus.fromCode(getString("status")),
            createdAtMillis = getTimestamp("createdAt")?.toDate()?.time,
            updatedAtMillis = getTimestamp("updatedAt")?.toDate()?.time
        )
    }
}
