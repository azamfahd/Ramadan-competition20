package com.example.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.domain.model.AccessRole
import com.example.domain.model.UserAccessSession
import com.example.domain.model.UserActivation
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.trialDataStore: DataStore<Preferences> by preferencesDataStore(name = "ramadan_quiz_trial")

data class LocalTrialState(
    val startedAtMillis: Long? = null,
    val expiresAtMillis: Long? = null,
    val maxSeenMillis: Long = 0L,
    val role: AccessRole = AccessRole.MANAGER
) {
    val hasUsedTrial: Boolean
        get() = startedAtMillis != null && expiresAtMillis != null

    fun isActiveNow(nowMillis: Long): Boolean {
        val exp = expiresAtMillis ?: return false
        if (startedAtMillis == null) return false
        val effectiveNow = maxOf(nowMillis, maxSeenMillis)
        return effectiveNow < exp
    }

    fun isExpiredNow(nowMillis: Long): Boolean {
        val exp = expiresAtMillis ?: return false
        if (startedAtMillis == null) return false
        val effectiveNow = maxOf(nowMillis, maxSeenMillis)
        return effectiveNow >= exp
    }

    fun remainingDaysAt(nowMillis: Long): Int {
        val exp = expiresAtMillis ?: return 0
        val effectiveNow = maxOf(nowMillis, maxSeenMillis)
        val diff = exp - effectiveNow
        if (diff <= 0L) return 0
        return ((diff + UserActivation.MILLIS_PER_DAY - 1L) / UserActivation.MILLIS_PER_DAY).toInt()
    }

    fun toSession(): UserAccessSession = UserAccessSession(
        uid = LOCAL_TRIAL_UID,
        email = "",
        displayName = "تجربة مجانية 3 أيام",
        role = role.takeIf { it in AccessRole.requestableRoles } ?: AccessRole.MANAGER,
        expiresAtMillis = expiresAtMillis,
        isLifetime = false,
        isTrial = true
    )

    companion object {
        const val LOCAL_TRIAL_UID = "local_trial"
    }
}

class LocalTrialManager(private val context: Context) {

    private object Keys {
        val STARTED_AT = longPreferencesKey("trial_started_at")
        val EXPIRES_AT = longPreferencesKey("trial_expires_at")
        val MAX_SEEN = longPreferencesKey("trial_max_seen")
        val ROLE = stringPreferencesKey("trial_role")
    }

    val trialStateFlow: Flow<LocalTrialState> = context.trialDataStore.data.map { prefs ->
        LocalTrialState(
            startedAtMillis = prefs[Keys.STARTED_AT],
            expiresAtMillis = prefs[Keys.EXPIRES_AT],
            maxSeenMillis = prefs[Keys.MAX_SEEN] ?: 0L,
            role = AccessRole.fromCode(prefs[Keys.ROLE])
                .takeIf { it in AccessRole.requestableRoles } ?: AccessRole.MANAGER
        )
    }

    suspend fun startDirectTrial(
        role: AccessRole,
        nowMillis: Long = System.currentTimeMillis()
    ): Boolean {
        var started = false
        val safeRole = role.takeIf { it in AccessRole.requestableRoles } ?: AccessRole.MANAGER
        context.trialDataStore.edit { prefs ->
            if (prefs[Keys.STARTED_AT] != null) {
                started = false
                return@edit
            }
            val durationMillis = UserActivation.TRIAL_DURATION_DAYS * UserActivation.MILLIS_PER_DAY
            prefs[Keys.STARTED_AT] = nowMillis
            prefs[Keys.EXPIRES_AT] = nowMillis + durationMillis
            prefs[Keys.MAX_SEEN] = nowMillis
            prefs[Keys.ROLE] = safeRole.name
            started = true
        }
        return started
    }

    suspend fun touchClock(nowMillis: Long = System.currentTimeMillis()) {
        context.trialDataStore.edit { prefs ->
            val currentMax = prefs[Keys.MAX_SEEN] ?: 0L
            if (nowMillis > currentMax) {
                prefs[Keys.MAX_SEEN] = nowMillis
            }
        }
    }
}
