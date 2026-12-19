package com.example.domain.model

import com.example.data.remote.model.UserActivationDto
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

import java.util.Date

class CloudAccessModelsTest {

    @Test
    fun `active approved activation computes remaining days and active status`() {
        val now = 1_700_000_000_000L
        val thirtyDaysLater = now + 30L * UserActivation.MILLIS_PER_DAY
        val activation = UserActivation(
            userId = "user1",
            displayName = "أحمد",
            email = "ahmed@example.com",
            organizationName = "مسابقة النور",
            note = "",
            requestedRole = AccessRole.MANAGER,
            approvedRole = AccessRole.MANAGER,
            requestedPlan = SubscriptionPlan.ONE_MONTH,
            requestedDays = 30,
            approvedDays = 30,
            status = ActivationStatus.APPROVED,
            rejectionReason = "",
            createdAtMillis = now,
            updatedAtMillis = now,
            activatedAtMillis = now,
            expiresAtMillis = thirtyDaysLater
        )

        assertTrue(activation.isActiveAt(now))
        assertFalse(activation.isExpiredAt(now))
        assertFalse(activation.isTrialSubscription)
        assertEquals(30, activation.remainingDaysAt(now))

        assertTrue(activation.isExpiredAt(thirtyDaysLater + 1000L))
        assertFalse(activation.isActiveAt(thirtyDaysLater + 1000L))
        assertEquals(0, activation.remainingDaysAt(thirtyDaysLater + 1000L))
    }

    @Test
    fun `lifetime approval never expires and returns null remaining days`() {
        val now = 1_700_000_000_000L
        val activation = UserActivation(
            userId = "user2",
            displayName = "خالد",
            email = "khaled@example.com",
            organizationName = "",
            note = "",
            requestedRole = AccessRole.TEAM_LEADER,
            approvedRole = AccessRole.TEAM_LEADER,
            requestedPlan = SubscriptionPlan.LIFETIME,
            requestedDays = 36500,
            approvedDays = 36500,
            status = ActivationStatus.APPROVED,
            rejectionReason = "",
            createdAtMillis = now,
            updatedAtMillis = now,
            activatedAtMillis = now,
            expiresAtMillis = null
        )

        assertTrue(activation.isLifetimeApproval)
        assertTrue(activation.isActiveAt(now + 10_000L * UserActivation.MILLIS_PER_DAY))
        assertFalse(activation.isExpiredAt(now + 10_000L * UserActivation.MILLIS_PER_DAY))
        assertNull(activation.remainingDaysAt(now))
    }

    @Test
    fun `access role permissions reflect manager team leader contestant and owner boundaries`() {
        assertTrue(AccessRole.OWNER.canOperateOwnerConsole)
        assertTrue(AccessRole.OWNER.canManageCompetition)
        assertTrue(AccessRole.OWNER.canOperateLiveSession)

        assertFalse(AccessRole.MANAGER.canOperateOwnerConsole)
        assertTrue(AccessRole.MANAGER.canManageCompetition)
        assertTrue(AccessRole.MANAGER.canOperateLiveSession)

        assertFalse(AccessRole.COMMITTEE_MEMBER.canOperateOwnerConsole)
        assertFalse(AccessRole.COMMITTEE_MEMBER.canManageCompetition)
        assertTrue(AccessRole.COMMITTEE_MEMBER.canOperateLiveSession)

        assertFalse(AccessRole.TEAM_LEADER.canOperateOwnerConsole)
        assertFalse(AccessRole.TEAM_LEADER.canManageCompetition)
        assertFalse(AccessRole.TEAM_LEADER.canOperateLiveSession)
        assertTrue(AccessRole.TEAM_LEADER.canViewAudienceDisplay)

        assertFalse(AccessRole.CONTESTANT.canOperateOwnerConsole)
        assertFalse(AccessRole.CONTESTANT.canManageCompetition)
        assertFalse(AccessRole.CONTESTANT.canOperateLiveSession)
        assertTrue(AccessRole.CONTESTANT.canViewAudienceDisplay)
    }

    @Test
    fun `createPendingMap omits document id field, sets usedTrial false, and sanitizes trial plan`() {
        val map = UserActivationDto.createPendingMap(
            uid = "u123",
            displayName = "سعيد",
            email = "saeed@example.com",
            organizationName = "مسجد السلام",
            note = "تفعيل شهر",
            requestedRole = AccessRole.CONTESTANT,
            requestedPlan = SubscriptionPlan.SIX_MONTHS
        )

        assertFalse(map.containsKey("id"))
        assertEquals("PENDING", map["status"])
        assertEquals("NONE", map["approvedRole"])
        assertEquals(0L, map["approvedDays"])
        assertEquals(180L, map["requestedDays"])
        assertEquals("CONTESTANT", map["requestedRole"])
        assertEquals(false, map["usedTrial"])

        val sanitizedMap = UserActivationDto.createPendingMap(
            uid = "u124",
            displayName = "ياسر",
            email = "yaser@example.com",
            organizationName = "",
            note = "",
            requestedRole = AccessRole.MANAGER,
            requestedPlan = SubscriptionPlan.TRIAL_3_DAYS
        )
        assertEquals("ONE_MONTH", sanitizedMap["requestedPlan"])
        assertEquals(30L, sanitizedMap["requestedDays"])
    }

    @Test
    fun `createTrialMap and PendingActivationDraft configure 3-day free trial accurately`() {
        val trialDraft = PendingActivationDraft(
            displayName = "ماجد",
            organizationName = "مسابقة النور",
            note = "",
            requestedRole = AccessRole.TEAM_LEADER,
            requestedPlan = SubscriptionPlan.TRIAL_3_DAYS
        )
        assertTrue(trialDraft.isTrialRequest)
        assertFalse(SubscriptionPlan.paidPlans.contains(SubscriptionPlan.TRIAL_3_DAYS))

        val expiry = Date(1_700_000_000_000L + 3L * UserActivation.MILLIS_PER_DAY)
        val trialMap = UserActivationDto.createTrialMap(
            uid = "u999",
            displayName = "ماجد",
            email = "majed@example.com",
            organizationName = "مسابقة النور",
            note = "",
            requestedRole = AccessRole.TEAM_LEADER,
            expiresAtDate = expiry
        )

        assertEquals("APPROVED", trialMap["status"])
        assertEquals("TEAM_LEADER", trialMap["requestedRole"])
        assertEquals("TEAM_LEADER", trialMap["approvedRole"])
        assertEquals("TRIAL_3_DAYS", trialMap["requestedPlan"])
        assertEquals(3L, trialMap["requestedDays"])
        assertEquals(3L, trialMap["approvedDays"])
        assertEquals(true, trialMap["usedTrial"])
        assertTrue(trialMap.containsKey("activatedAt"))
        assertTrue(trialMap.containsKey("expiresAt"))
    }

    @Test
    fun `local direct trial state tracks 3-day activity, clock rollback protection, and expiration`() {
        val start = 1_700_000_000_000L
        val threeDays = 3L * UserActivation.MILLIS_PER_DAY
        val activeTrial = com.example.data.preferences.LocalTrialState(
            startedAtMillis = start,
            expiresAtMillis = start + threeDays,
            maxSeenMillis = start + UserActivation.MILLIS_PER_DAY,
            role = AccessRole.MANAGER
        )

        assertTrue(activeTrial.hasUsedTrial)
        assertTrue(activeTrial.isActiveNow(start + UserActivation.MILLIS_PER_DAY))
        assertFalse(activeTrial.isExpiredNow(start + UserActivation.MILLIS_PER_DAY))
        assertEquals(2, activeTrial.remainingDaysAt(start + UserActivation.MILLIS_PER_DAY))

        // Session exposes direct trial flags without requiring Firebase UID
        val session = activeTrial.toSession()
        assertEquals(com.example.data.preferences.LocalTrialState.LOCAL_TRIAL_UID, session.uid)
        assertTrue(session.isTrial)
        assertEquals(AccessRole.MANAGER, session.role)

        // Rolling clock backward after maxSeenMillis passed expiry cannot reactivate expired trial
        val expiredByMaxSeen = activeTrial.copy(maxSeenMillis = start + threeDays + 1000L)
        assertFalse(expiredByMaxSeen.isActiveNow(start))
        assertTrue(expiredByMaxSeen.isExpiredNow(start))
        assertEquals(0, expiredByMaxSeen.remainingDaysAt(start))
    }

    @Test
    fun `owner email recognition accepts both configured owner accounts when verified`() {
        assertTrue(com.example.data.repository.ActivationRepository.isOwnerEmail("azamalhamady26@gmail.com", true))
        assertTrue(com.example.data.repository.ActivationRepository.isOwnerEmail("azamfahd25@gmail.com", true))
        assertTrue(com.example.data.repository.ActivationRepository.isOwnerEmail("  AzamFahd25@gmail.com ", true))
        assertFalse(com.example.data.repository.ActivationRepository.isOwnerEmail("azamfahd25@gmail.com", false))
        assertFalse(com.example.data.repository.ActivationRepository.isOwnerEmail("other@gmail.com", true))
        assertFalse(com.example.data.repository.ActivationRepository.isOwnerEmail(null, true))
    }

    @Test
    fun `device signature key is deterministic and changes when cert or device id changes`() {
        val key1 = com.example.security.DeviceSignatureHelper.buildDeviceSignatureKey(
            packageName = "com.aistudio.ramadanquiz.rmdnqz",
            signingCertSha256 = "ABC123DEF456",
            androidId = "device-001"
        )
        val key1Again = com.example.security.DeviceSignatureHelper.buildDeviceSignatureKey(
            packageName = "com.aistudio.ramadanquiz.rmdnqz",
            signingCertSha256 = "abc123def456",
            androidId = "device-001"
        )
        val keyDifferentDevice = com.example.security.DeviceSignatureHelper.buildDeviceSignatureKey(
            packageName = "com.aistudio.ramadanquiz.rmdnqz",
            signingCertSha256 = "ABC123DEF456",
            androidId = "device-002"
        )
        val keyTamperedCert = com.example.security.DeviceSignatureHelper.buildDeviceSignatureKey(
            packageName = "com.aistudio.ramadanquiz.rmdnqz",
            signingCertSha256 = "DEAD99BEEF00",
            androidId = "device-001"
        )

        assertTrue(key1.startsWith("RQ-"))
        assertEquals(key1, key1Again)
        assertFalse(key1 == keyDifferentDevice)
        assertFalse(key1 == keyTamperedCert)
    }

    @Test
    fun `activation device binding blocks mismatched devices and permits unbound or matching devices`() {
        val now = 1_700_000_000_000L
        val boundActivation = UserActivation(
            userId = "u1",
            displayName = "فهد",
            email = "fahd@example.com",
            organizationName = "",
            note = "",
            requestedRole = AccessRole.MANAGER,
            approvedRole = AccessRole.MANAGER,
            requestedPlan = SubscriptionPlan.ONE_MONTH,
            requestedDays = 30,
            approvedDays = 30,
            status = ActivationStatus.APPROVED,
            rejectionReason = "",
            deviceSignatureKey = "RQ-1111-2222-3333",
            boundDeviceKey = "RQ-1111-2222-3333",
            createdAtMillis = now,
            updatedAtMillis = now,
            activatedAtMillis = now,
            expiresAtMillis = now + 30L * UserActivation.MILLIS_PER_DAY
        )

        assertTrue(boundActivation.isDeviceBound)
        assertTrue(boundActivation.isAllowedOnDevice("RQ-1111-2222-3333"))
        assertFalse(boundActivation.isAllowedOnDevice("RQ-9999-8888-7777"))
        assertFalse(boundActivation.isAllowedOnDevice(""))

        val unboundActivation = boundActivation.copy(boundDeviceKey = "")
        assertFalse(unboundActivation.isDeviceBound)
        assertTrue(unboundActivation.isAllowedOnDevice("RQ-9999-8888-7777"))
    }

    @Test
    fun `google sign-in blocks non-owners without approved request and unlocks owners directly`() {
        val now = 1_700_000_000_000L

        val unrequestedState = com.example.presentation.screens.auth.AccessGateViewModel.resolveAccessStateForAccount(
            uid = "user-no-request",
            email = "normaluser@gmail.com",
            isEmailVerified = true,
            displayName = "مستخدم عادي",
            activation = null,
            nowMillis = now
        )
        assertTrue(unrequestedState is com.example.presentation.screens.auth.AccessGateUiState.NeedsRequest)

        val pendingActivation = UserActivation(
            userId = "user-pending",
            displayName = "سالم",
            email = "normaluser@gmail.com",
            organizationName = "",
            note = "",
            requestedRole = AccessRole.MANAGER,
            approvedRole = AccessRole.NONE,
            requestedPlan = SubscriptionPlan.ONE_MONTH,
            requestedDays = 30,
            approvedDays = 0,
            status = ActivationStatus.PENDING,
            rejectionReason = "",
            createdAtMillis = now,
            updatedAtMillis = now,
            activatedAtMillis = null,
            expiresAtMillis = null
        )
        val pendingState = com.example.presentation.screens.auth.AccessGateViewModel.resolveAccessStateForAccount(
            uid = "user-pending",
            email = "normaluser@gmail.com",
            isEmailVerified = true,
            activation = pendingActivation,
            nowMillis = now
        )
        assertTrue(pendingState is com.example.presentation.screens.auth.AccessGateUiState.WaitingApproval)

        val ownerState = com.example.presentation.screens.auth.AccessGateViewModel.resolveAccessStateForAccount(
            uid = "owner-2",
            email = "azamfahd25@gmail.com",
            isEmailVerified = true,
            displayName = "المالك",
            activation = null,
            nowMillis = now
        )
        assertTrue(ownerState is com.example.presentation.screens.auth.AccessGateUiState.Unlocked)
        assertEquals(
            AccessRole.OWNER,
            (ownerState as com.example.presentation.screens.auth.AccessGateUiState.Unlocked).session.role
        )

        val approvedActivation = pendingActivation.copy(
            status = ActivationStatus.APPROVED,
            approvedRole = AccessRole.MANAGER,
            approvedDays = 30,
            activatedAtMillis = now,
            expiresAtMillis = now + 30L * UserActivation.MILLIS_PER_DAY
        )
        val approvedState = com.example.presentation.screens.auth.AccessGateViewModel.resolveAccessStateForAccount(
            uid = "user-pending",
            email = "normaluser@gmail.com",
            isEmailVerified = true,
            activation = approvedActivation,
            nowMillis = now
        )
        assertTrue(approvedState is com.example.presentation.screens.auth.AccessGateUiState.Unlocked)
        assertEquals(
            AccessRole.MANAGER,
            (approvedState as com.example.presentation.screens.auth.AccessGateUiState.Unlocked).session.role
        )
    }

    @Test
    fun `submit activation outcome covers fresh submission, duplicate pending block, and already approved`() {
        val outcomes = com.example.data.repository.SubmitActivationOutcome.entries
        assertEquals(
            setOf(
                com.example.data.repository.SubmitActivationOutcome.SUBMITTED,
                com.example.data.repository.SubmitActivationOutcome.ALREADY_PENDING,
                com.example.data.repository.SubmitActivationOutcome.ALREADY_APPROVED
            ),
            outcomes.toSet()
        )
    }

    @Test
    fun `firestore rest client parses nanosecond iso timestamps accurately`() {
        val tsMillis = com.example.data.remote.FirestoreRestClient.parseIsoTimestamp("2026-12-10T03:29:42.123456789Z")
        assertTrue(tsMillis != null && tsMillis > 1_700_000_000_000L)

        val secondPrecisionMillis = com.example.data.remote.FirestoreRestClient.parseIsoTimestamp("2026-12-10T03:29:42Z")
        assertTrue(secondPrecisionMillis != null && secondPrecisionMillis > 1_700_000_000_000L)
        assertEquals(tsMillis!! - 123L, secondPrecisionMillis)
    }
}
