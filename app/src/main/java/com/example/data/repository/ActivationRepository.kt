package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.data.remote.OperationType
import com.example.data.remote.handleFirestoreError
import com.example.data.remote.model.UserActivationDto
import com.example.domain.model.AccessRole
import com.example.domain.model.ActivationStatus
import com.example.domain.model.SubscriptionPlan
import com.example.domain.model.UserActivation
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Source
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.Date

data class DatabaseConnectionReport(
    val projectId: String,
    val databaseId: String,
    val signedInEmail: String,
    val emailVerified: Boolean,
    val isOwnerAccount: Boolean,
    val serverConnected: Boolean,
    val recordsCount: Int?,
    val errorDetails: String? = null
)

enum class SubmitActivationOutcome {
    SUBMITTED,
    ALREADY_PENDING,
    ALREADY_APPROVED
}

class ActivationRepository(
    private val db: FirebaseFirestore,
    private val deviceInfoProvider: () -> com.example.security.DeviceSignatureInfo = {
        com.example.security.DeviceSignatureInfo(
            deviceSignatureKey = "RQ-DEFAULT-DEVICE",
            appSignatureSha256 = "",
            deviceModel = ""
        )
    }
) {
    constructor(context: Context) : this(
        db = FirebaseFirestore.getInstance(context.getString(R.string.firestore_database_id)),
        deviceInfoProvider = {
            com.example.security.DeviceSignatureHelper.readDeviceSignatureInfo(context)
        }
    )

    fun currentDeviceSignatureInfo(): com.example.security.DeviceSignatureInfo = deviceInfoProvider()

    private val activationsCollection get() = db.collection(COLLECTION_ACTIVATIONS)
    private val adminsCollection get() = db.collection(COLLECTION_ADMINS)

    fun observeMyActivation(uid: String): Flow<UserActivation?> =
        activationsCollection.document(uid)
            .snapshots()
            .map { snapshot ->
                if (!snapshot.exists()) {
                    null
                } else {
                    snapshot.toObject(
                        UserActivationDto::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )?.toDomain()
                }
            }
            .catch { error ->
                if (error is CancellationException) throw error
                handleFirestoreError(error, OperationType.GET, "$COLLECTION_ACTIVATIONS/$uid")
                throw error
            }

    fun observeIsDelegatedAdmin(uid: String): Flow<Boolean> =
        adminsCollection.document(uid)
            .snapshots()
            .map { snapshot -> snapshot.exists() }
            .catch { error ->
                if (error is CancellationException) throw error
                handleFirestoreError(error, OperationType.GET, "$COLLECTION_ADMINS/$uid")
                emit(false)
            }

    fun observeAllActivations(): Flow<List<UserActivation>> =
        activationsCollection
            .snapshots()
            .map { querySnapshot ->
                querySnapshot.documents.mapNotNull { doc ->
                    doc.toObject(
                        UserActivationDto::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )?.toDomain()
                }.sortedByDescending { item ->
                    item.updatedAtMillis ?: item.createdAtMillis ?: 0L
                }
            }
            .catch { error ->
                if (error is CancellationException) throw error
                handleFirestoreError(error, OperationType.LIST, COLLECTION_ACTIVATIONS)
                throw error
            }

    fun observePendingRequestsCount(): Flow<Int> =
        activationsCollection
            .whereEqualTo("status", ActivationStatus.PENDING.name)
            .snapshots()
            .map { snapshot -> snapshot.size() }
            .catch { error ->
                if (error is CancellationException) throw error
                handleFirestoreError(error, OperationType.LIST, COLLECTION_ACTIVATIONS)
                emit(0)
            }

    suspend fun submitOrUpdateRequest(
        user: FirebaseUser,
        displayName: String,
        organizationName: String,
        note: String,
        requestedRole: AccessRole,
        requestedPlan: SubscriptionPlan
    ): Result<SubmitActivationOutcome> {
        val uid = user.uid
        val docRef = activationsCollection.document(uid)
        val sanitizedRole = if (requestedRole in AccessRole.requestableRoles) {
            requestedRole
        } else {
            AccessRole.MANAGER
        }
        val sanitizedPlan = if (requestedPlan.isTrial) SubscriptionPlan.ONE_MONTH else requestedPlan
        val sanitizedEmail = sanitizeEmail(user, uid)
        val sanitizedName = sanitizeDisplayName(displayName, sanitizedEmail)
        val sanitizedOrg = organizationName.trim().take(100)
        val sanitizedNote = note.trim().take(300)

        val deviceInfo = currentDeviceSignatureInfo()

        return try {
            val existing = docRef.get(Source.SERVER).await()
            if (!existing.exists()) {
                val payload = UserActivationDto.createPendingMap(
                    uid = uid,
                    displayName = sanitizedName,
                    email = sanitizedEmail,
                    organizationName = sanitizedOrg,
                    note = sanitizedNote,
                    requestedRole = sanitizedRole,
                    requestedPlan = sanitizedPlan,
                    deviceSignatureKey = deviceInfo.deviceSignatureKey,
                    deviceModel = deviceInfo.deviceModel
                )
                docRef.set(payload).await()
                val verified = docRef.get(Source.SERVER).await()
                if (!verified.exists()) {
                    return Result.failure(
                        IllegalStateException("لم يتم تأكيد حفظ الطلب في قاعدة البيانات السحابية.")
                    )
                }
                Result.success(SubmitActivationOutcome.SUBMITTED)
            } else {
                val existingDomain = existing.toObject(
                    UserActivationDto::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )?.toDomain()
                val now = System.currentTimeMillis()
                when {
                    existingDomain?.status == ActivationStatus.PENDING ->
                        Result.success(SubmitActivationOutcome.ALREADY_PENDING)
                    existingDomain != null && existingDomain.isActiveAt(now) ->
                        Result.success(SubmitActivationOutcome.ALREADY_APPROVED)
                    else -> {
                        val updatePayload = UserActivationDto.resubmitUpdateMap(
                            displayName = sanitizedName,
                            organizationName = sanitizedOrg,
                            note = sanitizedNote,
                            requestedRole = sanitizedRole,
                            requestedPlan = sanitizedPlan,
                            deviceSignatureKey = deviceInfo.deviceSignatureKey,
                            deviceModel = deviceInfo.deviceModel
                        )
                        docRef.update(updatePayload).await()
                        docRef.get(Source.SERVER).await()
                        Result.success(SubmitActivationOutcome.SUBMITTED)
                    }
                }
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "$COLLECTION_ACTIVATIONS/$uid")
            Result.failure(e)
        }
    }

    suspend fun activateThreeDayTrial(
        user: FirebaseUser,
        displayName: String,
        organizationName: String,
        note: String,
        requestedRole: AccessRole
    ): Result<Unit> {
        val uid = user.uid
        val docRef = activationsCollection.document(uid)
        val sanitizedRole = if (requestedRole in AccessRole.requestableRoles) {
            requestedRole
        } else {
            AccessRole.MANAGER
        }
        val sanitizedEmail = sanitizeEmail(user, uid)
        val sanitizedName = sanitizeDisplayName(displayName, sanitizedEmail)
        val sanitizedOrg = organizationName.trim().take(100)
        val sanitizedNote = note.trim().take(300)
        val expiresAtDate = Date(
            System.currentTimeMillis() + UserActivation.TRIAL_DURATION_DAYS * UserActivation.MILLIS_PER_DAY
        )

        val deviceInfo = currentDeviceSignatureInfo()

        return try {
            val existing = docRef.get().await()
            if (!existing.exists()) {
                val payload = UserActivationDto.createTrialMap(
                    uid = uid,
                    displayName = sanitizedName,
                    email = sanitizedEmail,
                    organizationName = sanitizedOrg,
                    note = sanitizedNote,
                    requestedRole = sanitizedRole,
                    expiresAtDate = expiresAtDate,
                    deviceSignatureKey = deviceInfo.deviceSignatureKey,
                    deviceModel = deviceInfo.deviceModel
                )
                docRef.set(payload).await()
                Result.success(Unit)
            } else {
                val existingDomain = existing.toObject(
                    UserActivationDto::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )?.toDomain()
                if (existingDomain != null && (existingDomain.usedTrial ||
                        existingDomain.status !in listOf(ActivationStatus.PENDING, ActivationStatus.REJECTED))
                ) {
                    Result.failure(
                        IllegalStateException("تم استخدام التجربة المجانية لهذا الحساب مسبقاً.")
                    )
                } else {
                    val updatePayload = UserActivationDto.startTrialUpdateMap(
                        displayName = sanitizedName,
                        organizationName = sanitizedOrg,
                        note = sanitizedNote,
                        requestedRole = sanitizedRole,
                        expiresAtDate = expiresAtDate,
                        deviceSignatureKey = deviceInfo.deviceSignatureKey,
                        deviceModel = deviceInfo.deviceModel
                    )
                    docRef.update(updatePayload).await()
                    Result.success(Unit)
                }
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "$COLLECTION_ACTIVATIONS/$uid")
            Result.failure(e)
        }
    }

    private fun sanitizeEmail(user: FirebaseUser, uid: String): String =
        user.email?.trim()?.lowercase()
            ?.takeIf { it.length >= 3 }
            ?.take(150)
            ?: "${uid}@ramadanquiz.local".take(150)

    suspend fun testServerConnection(): DatabaseConnectionReport {
        val currentUser = runCatching { Firebase.auth.currentUser }.getOrNull()
        val projectId = runCatching { db.app.options.projectId }.getOrNull().orEmpty()
        val databaseId = runCatching {
            db.app.applicationContext.getString(R.string.firestore_database_id)
        }.getOrNull().orEmpty()
        val email = currentUser?.email.orEmpty()
        val emailVerified = currentUser?.isEmailVerified == true
        val owner = isOwnerUser(currentUser)

        return try {
            val snapshot = activationsCollection.get(Source.SERVER).await()
            DatabaseConnectionReport(
                projectId = projectId,
                databaseId = databaseId,
                signedInEmail = email,
                emailVerified = emailVerified,
                isOwnerAccount = owner,
                serverConnected = true,
                recordsCount = snapshot.size(),
                errorDetails = null
            )
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, COLLECTION_ACTIVATIONS)
            DatabaseConnectionReport(
                projectId = projectId,
                databaseId = databaseId,
                signedInEmail = email,
                emailVerified = emailVerified,
                isOwnerAccount = owner,
                serverConnected = false,
                recordsCount = null,
                errorDetails = describeFirestoreFailure(e)
            )
        }
    }

    fun describeFirestoreFailure(error: Throwable): String {
        val firestoreEx = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        val projectId = runCatching { db.app.options.projectId }.getOrNull().orEmpty()
        val databaseId = runCatching {
            db.app.applicationContext.getString(R.string.firestore_database_id)
        }.getOrNull().orEmpty()

        return when (firestoreEx?.code) {
            FirebaseFirestoreException.Code.NOT_FOUND ->
                "قاعدة البيانات ($databaseId) غير موجودة في المشروع ($projectId). تأكد من استخدام ملف google-services.json الصحيح الخاص بالمشروع."
            FirebaseFirestoreException.Code.PERMISSION_DENIED ->
                "تم رفض العملية من قواعد أمان Firestore (PERMISSION_DENIED). تأكد من نشر firestore.rules على قاعدة البيانات ($databaseId)."
            FirebaseFirestoreException.Code.UNAVAILABLE ->
                "تعذر الوصول إلى خادم قاعدة البيانات حالياً. تحقق من اتصال الإنترنت وأعد المحاولة."
            FirebaseFirestoreException.Code.UNAUTHENTICATED ->
                "جلسة المصادقة غير صالحة. سجّل الخروج ثم أعد تسجيل الدخول بحساب جوجل."
            else -> error.localizedMessage ?: "خطأ غير متوقع في الاتصال بقاعدة البيانات"
        }
    }

    private fun sanitizeDisplayName(displayName: String, sanitizedEmail: String): String =
        displayName.trim()
            .ifBlank { sanitizedEmail.substringBefore('@') }
            .ifBlank { "مستخدم" }
            .take(80)

    suspend fun approveActivation(
        targetUid: String,
        approvedRole: AccessRole,
        approvedDays: Int,
        isLifetime: Boolean,
        boundDeviceKey: String = ""
    ): Result<Unit> {
        val safeRole = if (approvedRole == AccessRole.NONE) AccessRole.MANAGER else approvedRole
        val safeDays = if (isLifetime) 36500 else approvedDays.coerceIn(1, 36500)
        val nowMillis = System.currentTimeMillis()
        val safeBoundKey = boundDeviceKey.trim()
            .replace(Regex("[^A-Za-z0-9\\-]"), "")
            .take(80)

        val updates = mutableMapOf<String, Any>(
            "approvedRole" to safeRole.name,
            "approvedDays" to safeDays.toLong(),
            "status" to ActivationStatus.APPROVED.name,
            "rejectionReason" to "",
            "boundDeviceKey" to safeBoundKey,
            "activatedAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        if (isLifetime) {
            updates["expiresAt"] = FieldValue.delete()
        } else {
            val expiryMillis = nowMillis + safeDays.toLong() * UserActivation.MILLIS_PER_DAY
            updates["expiresAt"] = Timestamp(Date(expiryMillis))
        }

        return try {
            activationsCollection.document(targetUid).update(updates).await()
            syncAdminDelegation(targetUid = targetUid, grantOwner = safeRole == AccessRole.OWNER)
            Result.success(Unit)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "$COLLECTION_ACTIVATIONS/$targetUid")
            Result.failure(e)
        }
    }

    suspend fun bindCurrentDeviceIfUnbound(uid: String): Result<Unit> {
        val info = currentDeviceSignatureInfo()
        val cleanKey = info.deviceSignatureKey.trim()
            .replace(Regex("[^A-Za-z0-9\\-]"), "")
            .take(80)
        if (cleanKey.length < 8) {
            return Result.success(Unit)
        }
        val updates = mapOf<String, Any>(
            "boundDeviceKey" to cleanKey,
            "deviceSignatureKey" to cleanKey,
            "deviceModel" to info.deviceModel.trim().take(80),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        return try {
            activationsCollection.document(uid).update(updates).await()
            Result.success(Unit)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "$COLLECTION_ACTIVATIONS/$uid")
            Result.failure(e)
        }
    }

    suspend fun updateDeviceBinding(targetUid: String, boundDeviceKey: String): Result<Unit> {
        val cleanKey = boundDeviceKey.trim()
            .replace(Regex("[^A-Za-z0-9\\-]"), "")
            .take(80)
        val updates = mapOf<String, Any>(
            "boundDeviceKey" to cleanKey,
            "updatedAt" to FieldValue.serverTimestamp()
        )
        return try {
            activationsCollection.document(targetUid).update(updates).await()
            Result.success(Unit)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "$COLLECTION_ACTIVATIONS/$targetUid")
            Result.failure(e)
        }
    }

    suspend fun extendSubscription(
        targetUid: String,
        currentExpiresAtMillis: Long?,
        currentApprovedDays: Int,
        extraDays: Int
    ): Result<Unit> {
        val safeExtra = extraDays.coerceIn(1, 36500)
        val nowMillis = System.currentTimeMillis()
        val baseMillis = maxOf(nowMillis, currentExpiresAtMillis ?: nowMillis)
        val newExpiryMillis = baseMillis + safeExtra.toLong() * UserActivation.MILLIS_PER_DAY
        val newApprovedDays = (currentApprovedDays + safeExtra).coerceIn(1, 36500)

        val updates = mapOf<String, Any>(
            "status" to ActivationStatus.APPROVED.name,
            "approvedDays" to newApprovedDays.toLong(),
            "rejectionReason" to "",
            "expiresAt" to Timestamp(Date(newExpiryMillis)),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        return try {
            activationsCollection.document(targetUid).update(updates).await()
            Result.success(Unit)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "$COLLECTION_ACTIVATIONS/$targetUid")
            Result.failure(e)
        }
    }

    suspend fun updateUserRole(
        targetUid: String,
        newRole: AccessRole
    ): Result<Unit> {
        val safeRole = if (newRole == AccessRole.NONE) AccessRole.CONTESTANT else newRole
        val updates = mapOf<String, Any>(
            "approvedRole" to safeRole.name,
            "updatedAt" to FieldValue.serverTimestamp()
        )
        return try {
            activationsCollection.document(targetUid).update(updates).await()
            syncAdminDelegation(targetUid = targetUid, grantOwner = safeRole == AccessRole.OWNER)
            Result.success(Unit)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "$COLLECTION_ACTIVATIONS/$targetUid")
            Result.failure(e)
        }
    }

    suspend fun rejectOrSuspendActivation(
        targetUid: String,
        newStatus: ActivationStatus,
        reason: String
    ): Result<Unit> {
        val safeStatus = when (newStatus) {
            ActivationStatus.REJECTED, ActivationStatus.SUSPENDED -> newStatus
            else -> ActivationStatus.SUSPENDED
        }
        val updates = mapOf<String, Any>(
            "status" to safeStatus.name,
            "rejectionReason" to reason.trim().take(300),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        return try {
            activationsCollection.document(targetUid).update(updates).await()
            syncAdminDelegation(targetUid = targetUid, grantOwner = false)
            Result.success(Unit)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "$COLLECTION_ACTIVATIONS/$targetUid")
            Result.failure(e)
        }
    }

    suspend fun deleteActivation(targetUid: String): Result<Unit> {
        return try {
            activationsCollection.document(targetUid).delete().await()
            syncAdminDelegation(targetUid = targetUid, grantOwner = false)
            Result.success(Unit)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "$COLLECTION_ACTIVATIONS/$targetUid")
            Result.failure(e)
        }
    }

    private suspend fun syncAdminDelegation(targetUid: String, grantOwner: Boolean) {
        val adminDoc = adminsCollection.document(targetUid)
        if (!grantOwner) {
            runCatching { adminDoc.delete().await() }
            return
        }
        val actSnap = activationsCollection.document(targetUid).get().await()
        val email = actSnap.getString("email")?.trim()?.takeIf { it.length >= 3 }?.take(150)
            ?: "$targetUid@ramadanquiz.local".take(150)
        val displayName = actSnap.getString("displayName")?.trim()?.take(80).orEmpty()
        val existingAdmin = adminDoc.get().await()
        if (!existingAdmin.exists()) {
            adminDoc.set(
                mapOf(
                    "userId" to targetUid,
                    "email" to email,
                    "displayName" to displayName,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        } else {
            adminDoc.update(
                mapOf(
                    "email" to email,
                    "displayName" to displayName,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }
    }

    companion object {
        const val OWNER_EMAIL = "azamalhamady26@gmail.com"
        const val SECONDARY_OWNER_EMAIL = "azamfahd25@gmail.com"
        val OWNER_EMAILS: Set<String> = setOf(
            OWNER_EMAIL,
            SECONDARY_OWNER_EMAIL
        )
        const val COLLECTION_ACTIVATIONS = "activations"
        const val COLLECTION_ADMINS = "admins"

        fun isOwnerEmail(email: String?, isEmailVerified: Boolean = true): Boolean {
            if (!isEmailVerified) return false
            val normalized = email?.trim()?.lowercase() ?: return false
            return normalized in OWNER_EMAILS
        }

        fun isOwnerUser(user: FirebaseUser?): Boolean {
            if (user == null) return false
            return isOwnerEmail(user.email, user.isEmailVerified)
        }
    }
}
