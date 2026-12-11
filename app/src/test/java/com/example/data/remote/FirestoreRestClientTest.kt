package com.example.data.remote

import com.example.domain.model.AccessRole
import com.example.domain.model.ActivationStatus
import com.example.domain.model.SubscriptionPlan
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class FirestoreRestClientTest {

    private fun newClient(): FirestoreRestClient = FirestoreRestClient(
        projectId = "ramadan-competition-20",
        databaseId = "(default)",
        apiKey = "test-api-key"
    )

    @Test
    fun `parseActivationDocumentJson decodes approved device request with all fields`() {
        val client = newClient()
        val docJson = """
            {
              "name": "projects/ramadan-competition-20/databases/(default)/documents/activations/device_RQ-1234-5678",
              "fields": {
                "userId": {"stringValue": "device_RQ-1234-5678"},
                "displayName": {"stringValue": "أحمد المسابق"},
                "email": {"stringValue": "ahmed@example.com"},
                "organizationName": {"stringValue": "مسابقة النور"},
                "note": {"stringValue": "770000000"},
                "requestedRole": {"stringValue": "MANAGER"},
                "approvedRole": {"stringValue": "MANAGER"},
                "requestedPlan": {"stringValue": "ONE_YEAR"},
                "requestedDays": {"integerValue": "365"},
                "approvedDays": {"integerValue": "365"},
                "status": {"stringValue": "APPROVED"},
                "rejectionReason": {"stringValue": ""},
                "usedTrial": {"booleanValue": false},
                "deviceSignatureKey": {"stringValue": "RQ-1234-5678"},
                "boundDeviceKey": {"stringValue": "RQ-1234-5678"},
                "deviceModel": {"stringValue": "Pixel 9"},
                "createdAt": {"timestampValue": "2026-12-10T01:00:00.000Z"},
                "updatedAt": {"timestampValue": "2026-12-10T02:00:00.000Z"},
                "activatedAt": {"timestampValue": "2026-12-10T02:00:00.000Z"},
                "expiresAt": {"timestampValue": "2027-12-10T02:00:00.000Z"}
              }
            }
        """.trimIndent()

        val parsed = client.parseActivationDocumentJson(docJson)
        assertNotNull(parsed)
        assertEquals("device_RQ-1234-5678", parsed?.userId)
        assertEquals("أحمد المسابق", parsed?.displayName)
        assertEquals("ahmed@example.com", parsed?.email)
        assertEquals("مسابقة النور", parsed?.organizationName)
        assertEquals(AccessRole.MANAGER, parsed?.requestedRole)
        assertEquals(AccessRole.MANAGER, parsed?.approvedRole)
        assertEquals(SubscriptionPlan.ONE_YEAR, parsed?.requestedPlan)
        assertEquals(ActivationStatus.APPROVED, parsed?.status)
        assertEquals(365, parsed?.requestedDays)
        assertEquals(365, parsed?.approvedDays)
        assertEquals("RQ-1234-5678", parsed?.deviceSignatureKey)
        assertEquals("RQ-1234-5678", parsed?.boundDeviceKey)
        assertEquals("Pixel 9", parsed?.deviceModel)
        assertNotNull(parsed?.createdAtMillis)
        assertNotNull(parsed?.updatedAtMillis)
        assertNotNull(parsed?.activatedAtMillis)
        assertNotNull(parsed?.expiresAtMillis)
        assertTrue(parsed?.isAllowedOnDevice("RQ-1234-5678") == true)
        assertFalse(parsed?.isAllowedOnDevice("RQ-OTHER") == true)
    }

    @Test
    fun `parseActivationDocumentJson falls back to document id when userId field missing and handles empty fields`() {
        val client = newClient()
        val pendingDocJson = """
            {
              "name": "projects/ramadan-competition-20/databases/(default)/documents/activations/device_RQ-9999",
              "fields": {
                "displayName": {"stringValue": "سالم"},
                "status": {"stringValue": "PENDING"},
                "requestedRole": {"stringValue": "TEAM_LEADER"},
                "requestedPlan": {"stringValue": "TRIAL_3_DAYS"},
                "createdAt": {"timestampValue": "2026-12-10T03:29:42.123456789Z"}
              }
            }
        """.trimIndent()

        val parsed = client.parseActivationDocumentJson(pendingDocJson)
        assertNotNull(parsed)
        assertEquals("device_RQ-9999", parsed?.userId)
        assertEquals(ActivationStatus.PENDING, parsed?.status)
        assertEquals(AccessRole.TEAM_LEADER, parsed?.requestedRole)
        assertEquals(AccessRole.NONE, parsed?.approvedRole)
        assertTrue(parsed?.usedTrial == true)
        assertNotNull(parsed?.createdAtMillis)

        assertNull(client.parseActivationDocumentJson("{}"))
        assertNull(client.parseActivationDocumentJson("""{"name": "projects/p/databases/(default)/documents/activations/doc1"}"""))
    }
}
