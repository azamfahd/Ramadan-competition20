package com.example.data.remote.model

import androidx.annotation.Keep
import com.example.domain.model.AccessRole
import com.example.domain.model.ActivationStatus
import com.example.domain.model.SubscriptionPlan
import com.example.domain.model.UserActivation
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

import java.util.Date

@Keep
@IgnoreExtraProperties
data class UserActivationDto(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val email: String = "",
    val organizationName: String = "",
    val note: String = "",
    val requestedRole: String = AccessRole.MANAGER.name,
    val approvedRole: String = AccessRole.NONE.name,
    val requestedPlan: String = SubscriptionPlan.ONE_MONTH.name,
    val requestedDays: Long = 30L,
    val approvedDays: Long = 0L,
    val status: String = ActivationStatus.PENDING.name,
    val rejectionReason: String = "",
    val usedTrial: Boolean = false,
    val deviceSignatureKey: String = "",
    val boundDeviceKey: String = "",
    val deviceModel: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
    val activatedAt: Timestamp? = null,
    val expiresAt: Timestamp? = null
) {
    fun toDomain(): UserActivation {
        val resolvedUid = userId.ifBlank { id }
        val resolvedPlan = SubscriptionPlan.fromCode(requestedPlan)
        return UserActivation(
            userId = resolvedUid,
            displayName = displayName,
            email = email,
            organizationName = organizationName,
            note = note,
            requestedRole = AccessRole.fromCode(requestedRole),
            approvedRole = AccessRole.fromCode(approvedRole),
            requestedPlan = resolvedPlan,
            requestedDays = requestedDays.toInt().coerceIn(1, 36500),
            approvedDays = approvedDays.toInt().coerceIn(0, 36500),
            status = ActivationStatus.fromCode(status),
            rejectionReason = rejectionReason,
            usedTrial = usedTrial || resolvedPlan.isTrial,
            deviceSignatureKey = deviceSignatureKey,
            boundDeviceKey = boundDeviceKey,
            deviceModel = deviceModel,
            createdAtMillis = createdAt?.toDate()?.time,
            updatedAtMillis = updatedAt?.toDate()?.time,
            activatedAtMillis = activatedAt?.toDate()?.time,
            expiresAtMillis = expiresAt?.toDate()?.time
        )
    }

    companion object {
        private fun sanitizeDeviceKey(key: String): String =
            key.trim()
                .replace(Regex("[^A-Za-z0-9\\-]"), "")
                .take(80)
                .ifBlank { "RQ-UNKNOWN-DEVICE" }

        fun createPendingMap(
            uid: String,
            displayName: String,
            email: String,
            organizationName: String,
            note: String,
            requestedRole: AccessRole,
            requestedPlan: SubscriptionPlan,
            deviceSignatureKey: String = "RQ-UNBOUND-PENDING",
            deviceModel: String = ""
        ): Map<String, Any> {
            val safePlan = if (requestedPlan.isTrial) SubscriptionPlan.ONE_MONTH else requestedPlan
            return mapOf(
                "userId" to uid,
                "displayName" to displayName,
                "email" to email,
                "organizationName" to organizationName,
                "note" to note,
                "requestedRole" to requestedRole.name,
                "approvedRole" to AccessRole.NONE.name,
                "requestedPlan" to safePlan.name,
                "requestedDays" to safePlan.days.toLong(),
                "approvedDays" to 0L,
                "status" to ActivationStatus.PENDING.name,
                "rejectionReason" to "",
                "usedTrial" to false,
                "deviceSignatureKey" to sanitizeDeviceKey(deviceSignatureKey),
                "boundDeviceKey" to "",
                "deviceModel" to deviceModel.trim().take(80),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        }

        fun resubmitUpdateMap(
            displayName: String,
            organizationName: String,
            note: String,
            requestedRole: AccessRole,
            requestedPlan: SubscriptionPlan,
            deviceSignatureKey: String = "RQ-UNBOUND-PENDING",
            deviceModel: String = ""
        ): Map<String, Any> {
            val safePlan = if (requestedPlan.isTrial) SubscriptionPlan.ONE_MONTH else requestedPlan
            return mapOf(
                "displayName" to displayName,
                "organizationName" to organizationName,
                "note" to note,
                "requestedRole" to requestedRole.name,
                "requestedPlan" to safePlan.name,
                "requestedDays" to safePlan.days.toLong(),
                "approvedRole" to AccessRole.NONE.name,
                "approvedDays" to 0L,
                "status" to ActivationStatus.PENDING.name,
                "rejectionReason" to "",
                "deviceSignatureKey" to sanitizeDeviceKey(deviceSignatureKey),
                "boundDeviceKey" to "",
                "deviceModel" to deviceModel.trim().take(80),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        }

        fun createTrialMap(
            uid: String,
            displayName: String,
            email: String,
            organizationName: String,
            note: String,
            requestedRole: AccessRole,
            expiresAtDate: Date,
            deviceSignatureKey: String = "RQ-UNBOUND-TRIAL",
            deviceModel: String = ""
        ): Map<String, Any> {
            val safeKey = sanitizeDeviceKey(deviceSignatureKey)
            return mapOf(
                "userId" to uid,
                "displayName" to displayName,
                "email" to email,
                "organizationName" to organizationName,
                "note" to note,
                "requestedRole" to requestedRole.name,
                "approvedRole" to requestedRole.name,
                "requestedPlan" to SubscriptionPlan.TRIAL_3_DAYS.name,
                "requestedDays" to UserActivation.TRIAL_DURATION_DAYS.toLong(),
                "approvedDays" to UserActivation.TRIAL_DURATION_DAYS.toLong(),
                "status" to ActivationStatus.APPROVED.name,
                "rejectionReason" to "",
                "usedTrial" to true,
                "deviceSignatureKey" to safeKey,
                "boundDeviceKey" to safeKey,
                "deviceModel" to deviceModel.trim().take(80),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
                "activatedAt" to FieldValue.serverTimestamp(),
                "expiresAt" to Timestamp(expiresAtDate)
            )
        }

        fun startTrialUpdateMap(
            displayName: String,
            organizationName: String,
            note: String,
            requestedRole: AccessRole,
            expiresAtDate: Date,
            deviceSignatureKey: String = "RQ-UNBOUND-TRIAL",
            deviceModel: String = ""
        ): Map<String, Any> {
            val safeKey = sanitizeDeviceKey(deviceSignatureKey)
            return mapOf(
                "displayName" to displayName,
                "organizationName" to organizationName,
                "note" to note,
                "requestedRole" to requestedRole.name,
                "approvedRole" to requestedRole.name,
                "requestedPlan" to SubscriptionPlan.TRIAL_3_DAYS.name,
                "requestedDays" to UserActivation.TRIAL_DURATION_DAYS.toLong(),
                "approvedDays" to UserActivation.TRIAL_DURATION_DAYS.toLong(),
                "status" to ActivationStatus.APPROVED.name,
                "rejectionReason" to "",
                "usedTrial" to true,
                "deviceSignatureKey" to safeKey,
                "boundDeviceKey" to safeKey,
                "deviceModel" to deviceModel.trim().take(80),
                "updatedAt" to FieldValue.serverTimestamp(),
                "activatedAt" to FieldValue.serverTimestamp(),
                "expiresAt" to Timestamp(expiresAtDate)
            )
        }
    }
}
