package com.example.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.domain.model.AccessRole
import com.example.domain.model.PendingActivationDraft
import com.example.domain.model.SubscriptionPlan
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.activationDataStore: DataStore<Preferences> by preferencesDataStore(name = "ramadan_quiz_activation_request")

data class LocalActivationRequestState(
    val hasPendingRequest: Boolean = false,
    val displayName: String = "",
    val organizationName: String = "",
    val note: String = "",
    val email: String = "",
    val requestedRole: AccessRole = AccessRole.MANAGER,
    val requestedPlan: SubscriptionPlan = SubscriptionPlan.ONE_MONTH,
    val submittedAtMillis: Long? = null,
    val deviceSignatureKey: String = ""
) {
    fun toDraft(): PendingActivationDraft = PendingActivationDraft(
        displayName = displayName,
        organizationName = organizationName,
        note = note,
        requestedRole = requestedRole,
        requestedPlan = requestedPlan,
        email = email
    )
}

class LocalActivationManager(private val context: Context) {

    private object Keys {
        val HAS_PENDING = booleanPreferencesKey("has_pending_request")
        val DISPLAY_NAME = stringPreferencesKey("request_display_name")
        val ORG_NAME = stringPreferencesKey("request_org_name")
        val NOTE = stringPreferencesKey("request_note")
        val EMAIL = stringPreferencesKey("request_email")
        val ROLE = stringPreferencesKey("request_role")
        val PLAN = stringPreferencesKey("request_plan")
        val SUBMITTED_AT = longPreferencesKey("request_submitted_at")
        val DEVICE_KEY = stringPreferencesKey("request_device_key")
    }

    val requestStateFlow: Flow<LocalActivationRequestState> = context.activationDataStore.data.map { prefs ->
        LocalActivationRequestState(
            hasPendingRequest = prefs[Keys.HAS_PENDING] ?: false,
            displayName = prefs[Keys.DISPLAY_NAME].orEmpty(),
            organizationName = prefs[Keys.ORG_NAME].orEmpty(),
            note = prefs[Keys.NOTE].orEmpty(),
            email = prefs[Keys.EMAIL].orEmpty(),
            requestedRole = AccessRole.fromCode(prefs[Keys.ROLE])
                .takeIf { it in AccessRole.requestableRoles } ?: AccessRole.MANAGER,
            requestedPlan = SubscriptionPlan.fromCode(prefs[Keys.PLAN])
                .takeIf { !it.isTrial } ?: SubscriptionPlan.ONE_MONTH,
            submittedAtMillis = prefs[Keys.SUBMITTED_AT],
            deviceSignatureKey = prefs[Keys.DEVICE_KEY].orEmpty()
        )
    }

    suspend fun saveRequest(
        draft: PendingActivationDraft,
        deviceSignatureKey: String,
        nowMillis: Long = System.currentTimeMillis()
    ) {
        context.activationDataStore.edit { prefs ->
            prefs[Keys.HAS_PENDING] = true
            prefs[Keys.DISPLAY_NAME] = draft.displayName
            prefs[Keys.ORG_NAME] = draft.organizationName
            prefs[Keys.NOTE] = draft.note
            prefs[Keys.EMAIL] = draft.email
            prefs[Keys.ROLE] = draft.requestedRole.name
            prefs[Keys.PLAN] = draft.requestedPlan.name
            prefs[Keys.SUBMITTED_AT] = nowMillis
            prefs[Keys.DEVICE_KEY] = deviceSignatureKey
        }
    }

    suspend fun clearRequest() {
        context.activationDataStore.edit { prefs ->
            prefs.clear()
        }
    }
}
