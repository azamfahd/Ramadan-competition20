package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.data.remote.FirestoreRestClient
import com.example.data.remote.FirestoreRestException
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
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

data class DeviceActivationSubmitResult(
    val outcome: SubmitActivationOutcome,
    val activation: UserActivation
)

sealed interface DeviceActivationObservation {
    data object Loading : DeviceActivationObservation
    data class Synced(
        val activation: UserActivation?,
        val timestampMillis: Long = System.currentTimeMillis()
    ) : DeviceActivationObservation
    data class SyncError(
        val message: String,
        val isFatalConfigOrPermissionError: Boolean,
        val timestampMillis: Long = System.currentTimeMillis()
    ) : DeviceActivationObservation
}

sealed interface AccountVerificationResult {
    data class OwnerVerified(val email: String, val displayName: String) : AccountVerificationResult
    data class ActivationVerified(val activation: UserActivation) : AccountVerificationResult
    data class PendingReview(val activation: UserActivation) : AccountVerificationResult
    data class RejectedOrSuspended(val activation: UserActivation, val isExpired: Boolean) : AccountVerificationResult
    data class DeviceMismatch(val activation: UserActivation) : AccountVerificationResult
    data object NotActivated : AccountVerificationResult
    data class Error(val message: String) : AccountVerificationResult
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
        db = run {
            val dbId = runCatching { context.getString(R.string.firestore_database_id).trim() }
                .getOrDefault("ramadanquizrmdnqz")
                .ifBlank { "ramadanquizrmdnqz" }
            if (dbId == "(default)") {
                FirebaseFirestore.getInstance()
            } else {
                FirebaseFirestore.getInstance(dbId)
            }
        },
        deviceInfoProvider = {
            com.example.security.DeviceSignatureHelper.readDeviceSignatureInfo(context)
        }
    )

    fun currentDeviceSignatureInfo(): com.example.security.DeviceSignatureInfo = deviceInfoProvider()

    private val databaseId: String by lazy {
        runCatching {
            db.app.applicationContext.getString(R.string.firestore_database_id).trim()
        }.getOrDefault("ramadanquizrmdnqz").ifBlank { "ramadanquizrmdnqz" }
    }

    private val restClient: FirestoreRestClient by lazy {
        FirestoreRestClient.fromFirebaseApp(db.app, databaseId)
    }

    private val activationsCollection get() = db.collection(COLLECTION_ACTIVATIONS)
    private val adminsCollection get() = db.collection(COLLECTION_ADMINS)
    private val ownerListRefreshSignal = MutableStateFlow(0)
    @Volatile
    private var sdkDegradedUntilMillis: Long = 0L

    private fun shouldPreferRestNow(): Boolean =
        System.currentTimeMillis() < sdkDegradedUntilMillis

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

    private fun isPermissionOrConfigError(error: Throwable): Boolean {
        val restEx = generateSequence(error) { it.cause }
            .filterIsInstance<FirestoreRestException>()
            .firstOrNull()
        if (restEx != null) {
            return restEx.httpCode == 403 ||
                restEx.httpCode == 404 ||
                restEx.httpCode == 401 ||
                restEx.status.equals("PERMISSION_DENIED", ignoreCase = true) ||
                restEx.status.equals("NOT_FOUND", ignoreCase = true) ||
                restEx.status.equals("UNAUTHENTICATED", ignoreCase = true)
        }
        val firestoreEx = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        return firestoreEx?.code == FirebaseFirestoreException.Code.PERMISSION_DENIED ||
            firestoreEx?.code == FirebaseFirestoreException.Code.NOT_FOUND ||
            firestoreEx?.code == FirebaseFirestoreException.Code.UNAUTHENTICATED
    }

    private fun sanitizeDeviceKey(key: String): String =
        key.trim()
            .replace(Regex("[^A-Za-z0-9\\-]"), "")
            .take(80)

    fun deviceDocumentId(deviceSignatureKey: String = currentDeviceSignatureInfo().deviceSignatureKey): String {
        val cleanKey = sanitizeDeviceKey(deviceSignatureKey).ifBlank { "RQ-DEFAULT-DEVICE" }
        return "device_$cleanKey"
    }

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
                val fallback = runCatching { restClient.getActivation(uid) }.getOrNull()
                emit(fallback)
            }

    fun observeDeviceActivationState(deviceSignatureKey: String): Flow<DeviceActivationObservation> = channelFlow {
        val cleanKey = sanitizeDeviceKey(deviceSignatureKey)
        if (cleanKey.length < 8) {
            send(DeviceActivationObservation.Synced(null))
            return@channelFlow
        }
        val docId = deviceDocumentId(cleanKey)
        var hasEmittedSynced = false
        var latestValue: UserActivation? = null

        send(DeviceActivationObservation.Loading)

        launch {
            activationsCollection.document(docId)
                .snapshots()
                .catch { /* Rely on REST poller below when gRPC is unavailable or rules differ */ }
                .collect { snap ->
                    val domain = if (snap.exists()) {
                        snap.toObject(
                            UserActivationDto::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )?.toDomain()
                    } else null

                    if (domain != null || !snap.metadata.isFromCache) {
                        if (!hasEmittedSynced || domain != latestValue) {
                            hasEmittedSynced = true
                            latestValue = domain
                            send(DeviceActivationObservation.Synced(domain))
                        }
                    }
                }
        }

        launch {
            while (true) {
                try {
                    val serverAct = restClient.getActivation(docId)
                    if (!hasEmittedSynced || serverAct != latestValue) {
                        hasEmittedSynced = true
                        latestValue = serverAct
                        send(DeviceActivationObservation.Synced(serverAct))
                    }
                    val delayMs = when {
                        latestValue?.status == ActivationStatus.PENDING -> 10_000L
                        latestValue?.status == ActivationStatus.APPROVED -> 60_000L
                        else -> 30_000L
                    }
                    delay(delayMs)
                } catch (ce: CancellationException) {
                    throw ce
                } catch (err: Exception) {
                    val isFatal = isPermissionOrConfigError(err)
                    if (!hasEmittedSynced || isFatal) {
                        send(
                            DeviceActivationObservation.SyncError(
                                message = describeFirestoreFailure(err),
                                isFatalConfigOrPermissionError = isFatal
                            )
                        )
                    }
                    if (isFatal) {
                        // Stop tight polling when Firestore rules deny access or database does not exist.
                        break
                    }
                    delay(30_000L)
                }
            }
        }
    }

    fun observeDeviceActivation(deviceSignatureKey: String): Flow<UserActivation?> =
        observeDeviceActivationState(deviceSignatureKey)
            .map { obs ->
                when (obs) {
                    is DeviceActivationObservation.Synced -> obs.activation
                    DeviceActivationObservation.Loading,
                    is DeviceActivationObservation.SyncError -> null
                }
            }

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    fun observeMyActivationForUser(
        user: FirebaseUser,
        deviceSignatureKey: String = ""
    ): Flow<UserActivation?> {
        val uid = user.uid
        val cleanEmail = user.email?.trim()?.lowercase().orEmpty()
        val devDocId = if (deviceSignatureKey.isNotBlank()) deviceDocumentId(deviceSignatureKey) else ""

        return channelFlow {
            var lastEmitted: UserActivation? = null

            launch {
                val sdkFlow = activationsCollection.document(uid)
                    .snapshots()
                    .flatMapLatest { docSnap ->
                        if (docSnap.exists()) {
                            val domain = docSnap.toObject(
                                UserActivationDto::class.java,
                                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                            )?.toDomain()
                            flowOf(domain)
                        } else if (devDocId.isNotBlank()) {
                            activationsCollection.document(devDocId)
                                .snapshots()
                                .map { devSnap ->
                                    if (devSnap.exists()) {
                                        devSnap.toObject(
                                            UserActivationDto::class.java,
                                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                                        )?.toDomain()
                                    } else null
                                }
                        } else {
                            flowOf(null)
                        }
                    }
                    .catch { /* fallback poller handles server lookup */ }

                sdkFlow.collect { act ->
                    if (act != null && act != lastEmitted) {
                        lastEmitted = act
                        send(act)
                    }
                }
            }

            launch {
                while (true) {
                    val serverAct = fetchActivationFromServer(
                        uid = uid,
                        email = cleanEmail,
                        deviceSignatureKey = deviceSignatureKey
                    )
                    if (serverAct != lastEmitted) {
                        lastEmitted = serverAct
                        send(serverAct)
                    }
                    delay(20_000L)
                }
            }
        }
    }

    suspend fun fetchActivationFromServer(
        uid: String,
        email: String? = null,
        deviceSignatureKey: String? = null
    ): UserActivation? = withContext(Dispatchers.IO) {
        // 1. Direct document by UID (SDK -> REST fallback)
        val byUid = getActivationByDocIdServer(uid)
        if (byUid != null) return@withContext byUid

        // 2. Query by email
        val cleanEmail = email?.trim()?.lowercase().orEmpty()
        if (cleanEmail.isNotBlank()) {
            val byEmailSdk = runCatching {
                withTimeout(SDK_TIMEOUT_MS) {
                    activationsCollection
                        .whereEqualTo("email", cleanEmail)
                        .limit(1)
                        .get(Source.SERVER)
                        .await()
                        .documents.firstOrNull()
                        ?.toObject(UserActivationDto::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        ?.toDomain()
                }
            }.getOrNull()
            if (byEmailSdk != null) return@withContext byEmailSdk

            val byEmailRest = runCatching { restClient.queryActivationByEmail(cleanEmail) }.getOrNull()
            if (byEmailRest != null) return@withContext byEmailRest
        }

        // 3. Direct document by deviceSignatureKey (device_RQ-...)
        val cleanDev = deviceSignatureKey?.trim().orEmpty()
        if (cleanDev.length >= 8) {
            val devDocId = deviceDocumentId(cleanDev)
            val byDeviceDoc = getActivationByDocIdServer(devDocId)
            if (byDeviceDoc != null) return@withContext byDeviceDoc
        }

        null
    }

    suspend fun getActivationByDocIdServer(docId: String): UserActivation? = withContext(Dispatchers.IO) {
        try {
            val snap = withTimeout(SDK_TIMEOUT_MS) {
                activationsCollection.document(docId).get(Source.SERVER).await()
            }
            if (snap.exists()) {
                return@withContext snap.toObject(
                    UserActivationDto::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )?.toDomain()
            }
        } catch (ce: CancellationException) {
            if (ce !is TimeoutCancellationException) throw ce
        } catch (_: Exception) {
            // Fall through to REST
        }

        return@withContext runCatching { restClient.getActivation(docId) }.getOrNull()
    }

    suspend fun checkDeviceActivationOnServer(
        deviceSignatureKey: String = currentDeviceSignatureInfo().deviceSignatureKey
    ): Result<UserActivation?> = withContext(Dispatchers.IO) {
        val docId = deviceDocumentId(deviceSignatureKey)
        if (!shouldPreferRestNow()) {
            try {
                val snap = withTimeout(SDK_TIMEOUT_MS) {
                    activationsCollection.document(docId).get(Source.SERVER).await()
                }
                markSdkHealthy()
                val domain = if (snap.exists()) {
                    snap.toObject(
                        UserActivationDto::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )?.toDomain()
                } else null
                return@withContext Result.success(domain)
            } catch (ce: CancellationException) {
                if (ce !is TimeoutCancellationException) throw ce
                markSdkTemporarilyDegraded()
            } catch (e: Exception) {
                if (!shouldFallbackToRest(e)) {
                    handleFirestoreError(e, OperationType.GET, "$COLLECTION_ACTIVATIONS/$docId")
                    return@withContext Result.failure(e)
                }
                markSdkTemporarilyDegraded()
            }
        }

        return@withContext try {
            val restAct = restClient.getActivation(docId)
            Result.success(restAct)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, "$COLLECTION_ACTIVATIONS/$docId")
            Result.failure(e)
        }
    }

    suspend fun verifyGoogleAccountWithDatabase(
        user: FirebaseUser,
        deviceSignatureKey: String = currentDeviceSignatureInfo().deviceSignatureKey
    ): AccountVerificationResult = withContext(Dispatchers.IO) {
        val email = user.email.orEmpty()
        val displayName = user.displayName.orEmpty()
        val isDelegatedAdmin = checkIsDelegatedAdminServer(user.uid)

        if (isOwnerEmail(email, user.isEmailVerified) || isDelegatedAdmin) {
            return@withContext AccountVerificationResult.OwnerVerified(
                email = email,
                displayName = displayName.ifBlank { "مالك البرنامج" }
            )
        }

        val activation = try {
            fetchActivationFromServer(
                uid = user.uid,
                email = email,
                deviceSignatureKey = deviceSignatureKey
            )
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            return@withContext AccountVerificationResult.Error(describeFirestoreFailure(e))
        }

        if (activation == null) {
            return@withContext AccountVerificationResult.NotActivated
        }

        val now = System.currentTimeMillis()
        when (activation.status) {
            ActivationStatus.PENDING -> AccountVerificationResult.PendingReview(activation)
            ActivationStatus.REJECTED -> AccountVerificationResult.RejectedOrSuspended(activation, isExpired = false)
            ActivationStatus.SUSPENDED -> AccountVerificationResult.RejectedOrSuspended(activation, isExpired = false)
            ActivationStatus.APPROVED -> {
                if (activation.approvedRole == AccessRole.NONE) {
                    AccountVerificationResult.PendingReview(activation)
                } else if (activation.isExpiredAt(now)) {
                    AccountVerificationResult.RejectedOrSuspended(activation, isExpired = true)
                } else if (deviceSignatureKey.isNotBlank() && !activation.isAllowedOnDevice(deviceSignatureKey)) {
                    AccountVerificationResult.DeviceMismatch(activation)
                } else {
                    // If this was a device_RQ-* activation and email isn't linked yet, link verified Google email
                    if (activation.userId.startsWith("device_RQ-") &&
                        user.isEmailVerified &&
                        email.isNotBlank() &&
                        !activation.email.equals(email, ignoreCase = true)
                    ) {
                        linkVerifiedEmailToDeviceActivation(activation.userId, email)
                    }
                    AccountVerificationResult.ActivationVerified(
                        activation.copy(email = email.ifBlank { activation.email })
                    )
                }
            }
        }
    }

    private suspend fun linkVerifiedEmailToDeviceActivation(docId: String, verifiedEmail: String) {
        val cleanEmail = verifiedEmail.trim().lowercase().take(150)
        val updates = mapOf<String, Any>(
            "email" to cleanEmail,
            "updatedAt" to FieldValue.serverTimestamp()
        )
        try {
            withTimeout(SDK_TIMEOUT_MS) {
                activationsCollection.document(docId).update(updates).await()
            }
        } catch (ce: CancellationException) {
            if (ce !is TimeoutCancellationException) throw ce
            runCatching {
                restClient.commitUpdateDocument(COLLECTION_ACTIVATIONS, docId, updates)
            }
        } catch (_: Exception) {
            runCatching {
                restClient.commitUpdateDocument(COLLECTION_ACTIVATIONS, docId, updates)
            }
        }
    }

    private suspend fun checkIsDelegatedAdminServer(uid: String): Boolean {
        try {
            val snap = withTimeout(SDK_TIMEOUT_MS) {
                adminsCollection.document(uid).get(Source.SERVER).await()
            }
            return snap.exists()
        } catch (ce: CancellationException) {
            if (ce !is TimeoutCancellationException) throw ce
        } catch (_: Exception) {
            // Fall through
        }
        return runCatching { restClient.isDelegatedAdmin(uid) }.getOrDefault(false)
    }

    fun observeIsDelegatedAdmin(uid: String): Flow<Boolean> =
        adminsCollection.document(uid)
            .snapshots()
            .map { snapshot -> snapshot.exists() }
            .catch { error ->
                if (error is CancellationException) throw error
                handleFirestoreError(error, OperationType.GET, "$COLLECTION_ADMINS/$uid")
                emit(runCatching { restClient.isDelegatedAdmin(uid) }.getOrDefault(false))
            }

    fun observeAllActivations(): Flow<List<UserActivation>> = channelFlow {
        var currentItems: List<UserActivation> = emptyList()

        // Listener 1: Live Firestore SDK snapshots
        launch {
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
                }
                .collect { items ->
                    if (items.isNotEmpty() || currentItems.isEmpty()) {
                        currentItems = items
                        send(items)
                    }
                }
        }

        // Listener 2: Official HTTPS REST sync (initial + whenever triggered)
        launch {
            ownerListRefreshSignal.collect {
                val restResult = runCatching { restClient.listActivations() }
                restResult.onSuccess { serverItems ->
                    currentItems = serverItems
                    send(serverItems)
                }.onFailure { err ->
                    if (currentItems.isEmpty()) {
                        val sdkRes = runCatching {
                            withTimeout(SDK_TIMEOUT_MS) {
                                activationsCollection.get(Source.SERVER).await().documents.mapNotNull { doc ->
                                    doc.toObject(
                                        UserActivationDto::class.java,
                                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                                    )?.toDomain()
                                }.sortedByDescending { it.updatedAtMillis ?: it.createdAtMillis ?: 0L }
                            }
                        }
                        sdkRes.onSuccess { sdkItems ->
                            currentItems = sdkItems
                            send(sdkItems)
                        }.onFailure {
                            handleFirestoreError(err, OperationType.LIST, COLLECTION_ACTIVATIONS)
                            throw err
                        }
                    }
                }
            }
        }

        // Listener 3: Periodic background REST refresh while Owner dashboard is open
        launch {
            while (true) {
                delay(25_000L)
                val refreshed = runCatching { restClient.listActivations() }.getOrNull()
                if (refreshed != null && refreshed != currentItems) {
                    currentItems = refreshed
                    send(refreshed)
                }
            }
        }
    }

    fun triggerOwnerListRefresh() {
        ownerListRefreshSignal.value++
    }

    fun observePendingRequestsCount(): Flow<Int> = channelFlow {
        var count = 0
        launch {
            activationsCollection
                .whereEqualTo("status", ActivationStatus.PENDING.name)
                .snapshots()
                .map { snapshot -> snapshot.size() }
                .catch { /* rely on REST fallback */ }
                .collect { c ->
                    count = c
                    send(c)
                }
        }
        launch {
            val restCount = runCatching {
                restClient.listActivations().count { it.status == ActivationStatus.PENDING }
            }.getOrNull()
            if (restCount != null && restCount != count) {
                send(restCount)
            }
        }
    }

    /**
     * Submits an activation request directly to Firestore WITHOUT requiring Google Sign-In.
     * Uses the device's cryptographic key as document ID (`activations/device_RQ-...`).
     * Always verifies the saved document directly from the Firestore server before succeeding.
     */
    suspend fun submitDeviceActivationRequest(
        displayName: String,
        organizationName: String,
        note: String,
        email: String = "",
        requestedRole: AccessRole,
        requestedPlan: SubscriptionPlan
    ): Result<DeviceActivationSubmitResult> = withContext(Dispatchers.IO) {
        val deviceInfo = currentDeviceSignatureInfo()
        val cleanKey = sanitizeDeviceKey(deviceInfo.deviceSignatureKey)
        if (cleanKey.length < 8) {
            return@withContext Result.failure(
                IllegalStateException("تعذر قراءة مفتاح توقيع الجهاز لإرسال الطلب.")
            )
        }

        val docId = deviceDocumentId(cleanKey)
        val sanitizedRole = if (requestedRole in AccessRole.requestableRoles) {
            requestedRole
        } else {
            AccessRole.MANAGER
        }
        val sanitizedPlan = if (requestedPlan.isTrial) SubscriptionPlan.ONE_MONTH else requestedPlan
        val cleanEmail = email.trim().lowercase()
            .takeIf { it.contains('@') && it.length in 3..150 }
            ?: "${docId.lowercase()}@ramadanquiz.local".take(150)
        val sanitizedName = sanitizeDisplayName(displayName, cleanEmail)
        val sanitizedOrg = organizationName.trim().take(100)
        val sanitizedNote = note.trim().take(300)

        // Check existing server state cleanly (propagates real permission/network errors immediately)
        val existingResult = checkDeviceActivationOnServer(cleanKey)
        val existing = existingResult.getOrElse { err ->
            return@withContext Result.failure(err)
        }

        val now = System.currentTimeMillis()
        when {
            existing?.status == ActivationStatus.PENDING ->
                return@withContext Result.success(
                    DeviceActivationSubmitResult(SubmitActivationOutcome.ALREADY_PENDING, existing)
                )
            existing != null && existing.isActiveAt(now) ->
                return@withContext Result.success(
                    DeviceActivationSubmitResult(SubmitActivationOutcome.ALREADY_APPROVED, existing)
                )
        }

        val isCreate = existing == null
        val payload = if (isCreate) {
            UserActivationDto.createPendingMap(
                uid = docId,
                displayName = sanitizedName,
                email = cleanEmail,
                organizationName = sanitizedOrg,
                note = sanitizedNote,
                requestedRole = sanitizedRole,
                requestedPlan = sanitizedPlan,
                deviceSignatureKey = cleanKey,
                deviceModel = deviceInfo.deviceModel
            )
        } else {
            UserActivationDto.resubmitUpdateMap(
                displayName = sanitizedName,
                organizationName = sanitizedOrg,
                note = sanitizedNote,
                requestedRole = sanitizedRole,
                requestedPlan = sanitizedPlan,
                deviceSignatureKey = cleanKey,
                deviceModel = deviceInfo.deviceModel
            ).toMutableMap().apply {
                put("email", cleanEmail)
            }
        }

        // Try Firestore SDK first (if healthy), otherwise go straight to official HTTPS REST API
        val docRef = activationsCollection.document(docId)
        if (!shouldPreferRestNow()) {
            try {
                val verifiedActivation = withTimeout(SDK_TIMEOUT_MS) {
                    if (isCreate) {
                        docRef.set(payload).await()
                    } else {
                        docRef.update(payload).await()
                    }
                    val verifiedSnap = docRef.get(Source.SERVER).await()
                    if (!verifiedSnap.exists()) {
                        throw IllegalStateException("لم يتم تأكيد حفظ الطلب في قاعدة البيانات السحابية.")
                    }
                    verifiedSnap.toObject(
                        UserActivationDto::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )?.toDomain() ?: throw IllegalStateException("تعذر قراءة بيانات الطلب المحفوظ من قاعدة البيانات.")
                }
                markSdkHealthy()
                return@withContext Result.success(
                    DeviceActivationSubmitResult(SubmitActivationOutcome.SUBMITTED, verifiedActivation)
                )
            } catch (ce: CancellationException) {
                if (ce !is TimeoutCancellationException) throw ce
                markSdkTemporarilyDegraded()
            } catch (e: Exception) {
                if (!shouldFallbackToRest(e)) {
                    handleFirestoreError(e, OperationType.WRITE, "$COLLECTION_ACTIVATIONS/$docId")
                    return@withContext Result.failure(e)
                }
                markSdkTemporarilyDegraded()
            }
        }

        // Official Firestore HTTPS REST API write + server readback verification
        return@withContext try {
            if (isCreate) {
                restClient.commitSetDocument(
                    collection = COLLECTION_ACTIVATIONS,
                    docId = docId,
                    fields = payload,
                    requireNotExists = true
                )
            } else {
                restClient.commitUpdateDocument(
                    collection = COLLECTION_ACTIVATIONS,
                    docId = docId,
                    updates = payload
                )
            }
            val verifiedRest = restClient.getActivation(docId)
                ?: throw IllegalStateException("لم يتم تأكيد حفظ الطلب في قاعدة البيانات عبر الشبكة.")
            if (verifiedRest.userId.isBlank()) {
                throw IllegalStateException("تعذر التحقق من حفظ الطلب.")
            }
            Result.success(
                DeviceActivationSubmitResult(SubmitActivationOutcome.SUBMITTED, verifiedRest)
            )
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "$COLLECTION_ACTIVATIONS/$docId")
            Result.failure(e)
        }
    }

    suspend fun submitOrUpdateRequest(
        user: FirebaseUser,
        displayName: String,
        organizationName: String,
        note: String,
        requestedRole: AccessRole,
        requestedPlan: SubscriptionPlan
    ): Result<SubmitActivationOutcome> = withContext(Dispatchers.IO) {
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

        val existing = getActivationByDocIdServer(uid)
        val now = System.currentTimeMillis()
        when {
            existing?.status == ActivationStatus.PENDING ->
                return@withContext Result.success(SubmitActivationOutcome.ALREADY_PENDING)
            existing != null && existing.isActiveAt(now) ->
                return@withContext Result.success(SubmitActivationOutcome.ALREADY_APPROVED)
        }

        val isCreate = existing == null
        val payload = if (isCreate) {
            UserActivationDto.createPendingMap(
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
        } else {
            UserActivationDto.resubmitUpdateMap(
                displayName = sanitizedName,
                organizationName = sanitizedOrg,
                note = sanitizedNote,
                requestedRole = sanitizedRole,
                requestedPlan = sanitizedPlan,
                deviceSignatureKey = deviceInfo.deviceSignatureKey,
                deviceModel = deviceInfo.deviceModel
            )
        }

        try {
            withTimeout(SDK_TIMEOUT_MS) {
                if (isCreate) {
                    docRef.set(payload).await()
                } else {
                    docRef.update(payload).await()
                }
                val verified = docRef.get(Source.SERVER).await()
                if (!verified.exists()) {
                    throw IllegalStateException("لم يتم تأكيد حفظ الطلب في قاعدة البيانات السحابية.")
                }
            }
            return@withContext Result.success(SubmitActivationOutcome.SUBMITTED)
        } catch (ce: CancellationException) {
            if (ce !is TimeoutCancellationException) throw ce
        } catch (e: Exception) {
            if (!shouldFallbackToRest(e)) {
                handleFirestoreError(e, OperationType.WRITE, "$COLLECTION_ACTIVATIONS/$uid")
                return@withContext Result.failure(e)
            }
        }

        return@withContext try {
            if (isCreate) {
                restClient.commitSetDocument(
                    collection = COLLECTION_ACTIVATIONS,
                    docId = uid,
                    fields = payload,
                    requireNotExists = true
                )
            } else {
                restClient.commitUpdateDocument(
                    collection = COLLECTION_ACTIVATIONS,
                    docId = uid,
                    updates = payload
                )
            }
            Result.success(SubmitActivationOutcome.SUBMITTED)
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
    ): Result<Unit> = withContext(Dispatchers.IO) {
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

        return@withContext try {
            val existing = getActivationByDocIdServer(uid)
            if (existing == null) {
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
                try {
                    withTimeout(SDK_TIMEOUT_MS) { docRef.set(payload).await() }
                } catch (ce: CancellationException) {
                    if (ce !is TimeoutCancellationException) throw ce
                    restClient.commitSetDocument(COLLECTION_ACTIVATIONS, uid, payload, requireNotExists = true)
                } catch (e: Exception) {
                    if (shouldFallbackToRest(e)) {
                        restClient.commitSetDocument(COLLECTION_ACTIVATIONS, uid, payload, requireNotExists = true)
                    } else throw e
                }
                Result.success(Unit)
            } else {
                if (existing.usedTrial ||
                    existing.status !in listOf(ActivationStatus.PENDING, ActivationStatus.REJECTED)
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
                    try {
                        withTimeout(SDK_TIMEOUT_MS) { docRef.update(updatePayload).await() }
                    } catch (ce: CancellationException) {
                        if (ce !is TimeoutCancellationException) throw ce
                        restClient.commitUpdateDocument(COLLECTION_ACTIVATIONS, uid, updatePayload)
                    } catch (e: Exception) {
                        if (shouldFallbackToRest(e)) {
                            restClient.commitUpdateDocument(COLLECTION_ACTIVATIONS, uid, updatePayload)
                        } else throw e
                    }
                    Result.success(Unit)
                }
            }
        } catch (ce: CancellationException) {
            if (ce is TimeoutCancellationException) {
                return@withContext Result.failure(ce)
            }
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
        val email = currentUser?.email.orEmpty()
        val emailVerified = currentUser?.isEmailVerified == true
        val owner = isOwnerUser(currentUser)

        // 1. Try Firestore SDK direct server read
        try {
            val snapshot = withTimeout(SDK_TIMEOUT_MS) {
                activationsCollection.get(Source.SERVER).await()
            }
            return DatabaseConnectionReport(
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
            if (ce !is TimeoutCancellationException) throw ce
        } catch (sdkErr: Exception) {
            if (!shouldFallbackToRest(sdkErr)) {
                handleFirestoreError(sdkErr, OperationType.LIST, COLLECTION_ACTIVATIONS)
                return DatabaseConnectionReport(
                    projectId = projectId,
                    databaseId = databaseId,
                    signedInEmail = email,
                    emailVerified = emailVerified,
                    isOwnerAccount = owner,
                    serverConnected = false,
                    recordsCount = null,
                    errorDetails = describeFirestoreFailure(sdkErr)
                )
            }
        }

        // 2. Fallback: Test via official HTTPS REST API
        return try {
            val items = restClient.listActivations()
            triggerOwnerListRefresh()
            DatabaseConnectionReport(
                projectId = projectId,
                databaseId = databaseId,
                signedInEmail = email,
                emailVerified = emailVerified,
                isOwnerAccount = owner,
                serverConnected = true,
                recordsCount = items.size,
                errorDetails = null
            )
        } catch (ce: CancellationException) {
            throw ce
        } catch (restErr: Exception) {
            handleFirestoreError(restErr, OperationType.LIST, COLLECTION_ACTIVATIONS)
            DatabaseConnectionReport(
                projectId = projectId,
                databaseId = databaseId,
                signedInEmail = email,
                emailVerified = emailVerified,
                isOwnerAccount = owner,
                serverConnected = false,
                recordsCount = null,
                errorDetails = describeFirestoreFailure(restErr)
            )
        }
    }

    fun describeFirestoreFailure(error: Throwable): String {
        val restEx = generateSequence(error) { it.cause }
            .filterIsInstance<FirestoreRestException>()
            .firstOrNull()
        val projectId = runCatching { db.app.options.projectId }.getOrNull().orEmpty()

        if (restEx != null) {
            return when {
                restEx.httpCode == 404 || restEx.status.equals("NOT_FOUND", ignoreCase = true) ->
                    "تم الوصول لمشروع ($projectId) لكن قاعدة Cloud Firestore بالمعرّف ($databaseId) غير منشأة بعد داخله (أو تم إنشاؤها باسم مختلف أو كـ Realtime Database).\n" +
                        "افتح Firebase Console ← Firestore Database ← اضغط Create database واختر المعرّف ($databaseId).\n" +
                        "التفاصيل: ${restEx.message}"
                restEx.httpCode == 403 || restEx.status.equals("PERMISSION_DENIED", ignoreCase = true) ->
                    "تم رفض الوصول إلى قاعدة البيانات ($databaseId) في المشروع ($projectId) من قواعد الأمان (PERMISSION_DENIED).\n" +
                        "تأكد من نشر محتوى ملف firestore.rules داخل تبويب Rules الخاص بالقاعدة ($databaseId) في Firebase Console.\n" +
                        "التفاصيل: ${restEx.message}"
                restEx.httpCode == 401 || restEx.status.equals("UNAUTHENTICATED", ignoreCase = true) ->
                    "جلسة المصادقة غير صالحة. أعد تسجيل الدخول بحساب جوجل."
                else ->
                    "تعذر الاتصال بخادم قاعدة البيانات (HTTP ${restEx.httpCode} - ${restEx.status}): ${restEx.message}"
            }
        }

        if (error is TimeoutCancellationException) {
            return "انتهت مهلة الاتصال بخادم قاعدة البيانات ($projectId / $databaseId). تحقق من اتصال الإنترنت وأعد المحاولة."
        }

        val firestoreEx = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        val rawDetail = firestoreEx?.message?.takeIf { it.isNotBlank() }

        if (firestoreEx != null) {
            return when (firestoreEx.code) {
                FirebaseFirestoreException.Code.NOT_FOUND ->
                    "قاعدة البيانات ($databaseId) غير موجودة في المشروع ($projectId). تأكد من تفعيل Cloud Firestore وإنشاء القاعدة."
                FirebaseFirestoreException.Code.PERMISSION_DENIED ->
                    "تم رفض العملية من قواعد أمان Firestore (PERMISSION_DENIED). تأكد من نشر firestore.rules على قاعدة البيانات ($databaseId)."
                FirebaseFirestoreException.Code.UNAVAILABLE ->
                    "تعذر الوصول إلى خادم قاعدة البيانات حالياً. تحقق من اتصال الإنترنت وأعد المحاولة." +
                        (if (rawDetail != null) "\n($rawDetail)" else "")
                FirebaseFirestoreException.Code.UNAUTHENTICATED ->
                    "جلسة المصادقة غير صالحة. سجّل الخروج ثم أعد تسجيل الدخول بحساب جوجل."
                else -> firestoreEx.localizedMessage ?: "خطأ غير متوقع في الاتصال بقاعدة البيانات"
            }
        }

        val ioEx = generateSequence(error) { it.cause }
            .filterIsInstance<java.io.IOException>()
            .firstOrNull()
        if (ioEx != null) {
            return when (ioEx) {
                is java.net.UnknownHostException ->
                    "تعذر الوصول إلى خادم Firebase ($projectId). تحقق من اتصال الإنترنت أو DNS."
                is java.net.SocketTimeoutException ->
                    "انتهت مهلة الاتصال بالخادم السحابي. تحقق من سرعة الإنترنت وأعد المحاولة."
                else ->
                    "تعذر الاتصال بخادم قاعدة البيانات: ${ioEx.localizedMessage ?: "تحقق من اتصال الإنترنت"}"
            }
        }

        return error.localizedMessage ?: "خطأ غير متوقع في الاتصال بقاعدة البيانات"
    }

    private fun sanitizeDisplayName(displayName: String, sanitizedEmail: String): String =
        displayName.trim()
            .ifBlank { sanitizedEmail.substringBefore('@') }
            .ifBlank { "مستخدم" }
            .take(80)

    private suspend fun executeUpdateWithFallback(
        docId: String,
        updates: Map<String, Any>,
        opType: OperationType = OperationType.UPDATE
    ) {
        try {
            withTimeout(SDK_TIMEOUT_MS) {
                activationsCollection.document(docId).update(updates).await()
            }
            return
        } catch (ce: CancellationException) {
            if (ce !is TimeoutCancellationException) throw ce
        } catch (e: Exception) {
            if (!shouldFallbackToRest(e)) {
                handleFirestoreError(e, opType, "$COLLECTION_ACTIVATIONS/$docId")
                throw e
            }
        }
        restClient.commitUpdateDocument(COLLECTION_ACTIVATIONS, docId, updates)
        triggerOwnerListRefresh()
    }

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
        val safeBoundKey = sanitizeDeviceKey(boundDeviceKey)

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
            executeUpdateWithFallback(targetUid, updates)
            runCatching { syncAdminDelegation(targetUid = targetUid, grantOwner = safeRole == AccessRole.OWNER) }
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
        val cleanKey = sanitizeDeviceKey(info.deviceSignatureKey)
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
            executeUpdateWithFallback(uid, updates)
            Result.success(Unit)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "$COLLECTION_ACTIVATIONS/$uid")
            Result.failure(e)
        }
    }

    suspend fun updateDeviceBinding(targetUid: String, boundDeviceKey: String): Result<Unit> {
        val cleanKey = sanitizeDeviceKey(boundDeviceKey)
        val updates = mapOf<String, Any>(
            "boundDeviceKey" to cleanKey,
            "updatedAt" to FieldValue.serverTimestamp()
        )
        return try {
            executeUpdateWithFallback(targetUid, updates)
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
            executeUpdateWithFallback(targetUid, updates)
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
            executeUpdateWithFallback(targetUid, updates)
            runCatching { syncAdminDelegation(targetUid = targetUid, grantOwner = safeRole == AccessRole.OWNER) }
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
            executeUpdateWithFallback(targetUid, updates)
            runCatching { syncAdminDelegation(targetUid = targetUid, grantOwner = false) }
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
            var deletedViaSdk = false
            try {
                withTimeout(SDK_TIMEOUT_MS) {
                    activationsCollection.document(targetUid).delete().await()
                }
                deletedViaSdk = true
            } catch (ce: CancellationException) {
                if (ce !is TimeoutCancellationException) throw ce
            } catch (e: Exception) {
                if (!shouldFallbackToRest(e)) throw e
            }
            if (!deletedViaSdk) {
                restClient.deleteDocument(COLLECTION_ACTIVATIONS, targetUid)
            }
            triggerOwnerListRefresh()
            runCatching { syncAdminDelegation(targetUid = targetUid, grantOwner = false) }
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
            runCatching {
                withTimeout(SDK_TIMEOUT_MS) { adminDoc.delete().await() }
            }.onFailure {
                runCatching { restClient.deleteDocument(COLLECTION_ADMINS, targetUid) }
            }
            return
        }
        val activation = getActivationByDocIdServer(targetUid)
        val email = activation?.email?.trim()?.takeIf { it.length >= 3 }?.take(150)
            ?: "$targetUid@ramadanquiz.local".take(150)
        val displayName = activation?.displayName?.trim()?.take(80).orEmpty()
        val isExistingAdmin = checkIsDelegatedAdminServer(targetUid)
        if (!isExistingAdmin) {
            val payload = mapOf<String, Any>(
                "userId" to targetUid,
                "email" to email,
                "displayName" to displayName,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            try {
                withTimeout(SDK_TIMEOUT_MS) { adminDoc.set(payload).await() }
            } catch (ce: CancellationException) {
                if (ce !is TimeoutCancellationException) throw ce
                restClient.commitSetDocument(COLLECTION_ADMINS, targetUid, payload, requireNotExists = false)
            } catch (_: Exception) {
                restClient.commitSetDocument(COLLECTION_ADMINS, targetUid, payload, requireNotExists = false)
            }
        } else {
            val payload = mapOf<String, Any>(
                "email" to email,
                "displayName" to displayName,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            try {
                withTimeout(SDK_TIMEOUT_MS) { adminDoc.update(payload).await() }
            } catch (ce: CancellationException) {
                if (ce !is TimeoutCancellationException) throw ce
                restClient.commitUpdateDocument(COLLECTION_ADMINS, targetUid, payload)
            } catch (_: Exception) {
                restClient.commitUpdateDocument(COLLECTION_ADMINS, targetUid, payload)
            }
        }
    }

    companion object {
        private const val SDK_TIMEOUT_MS = 5_000L
        private const val SDK_DEGRADED_COOLDOWN_MS = 120_000L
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
