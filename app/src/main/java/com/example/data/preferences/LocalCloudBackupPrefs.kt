package com.example.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.cloudBackupPrefsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "ramadan_cloud_backup_prefs"
)

data class CloudBackupPrefsState(
    val autoBackupEnabled: Boolean = true,
    val lastSyncedAtMillis: Long = 0L,
    val lastSyncedUid: String = "",
    val lastSyncedEmail: String = "",
    val lastSyncedSummaryLabel: String = ""
)

class LocalCloudBackupPrefs(private val context: Context) {

    private object Keys {
        val AUTO_BACKUP_ENABLED = booleanPreferencesKey("auto_backup_enabled")
        val LAST_SYNCED_AT_MILLIS = longPreferencesKey("last_synced_at_millis")
        val LAST_SYNCED_UID = stringPreferencesKey("last_synced_uid")
        val LAST_SYNCED_EMAIL = stringPreferencesKey("last_synced_email")
        val LAST_SYNCED_SUMMARY_LABEL = stringPreferencesKey("last_synced_summary_label")
    }

    val prefsFlow: Flow<CloudBackupPrefsState> = context.cloudBackupPrefsDataStore.data.map { prefs ->
        CloudBackupPrefsState(
            autoBackupEnabled = prefs[Keys.AUTO_BACKUP_ENABLED] ?: true,
            lastSyncedAtMillis = prefs[Keys.LAST_SYNCED_AT_MILLIS] ?: 0L,
            lastSyncedUid = prefs[Keys.LAST_SYNCED_UID].orEmpty(),
            lastSyncedEmail = prefs[Keys.LAST_SYNCED_EMAIL].orEmpty(),
            lastSyncedSummaryLabel = prefs[Keys.LAST_SYNCED_SUMMARY_LABEL].orEmpty()
        )
    }

    suspend fun readCurrent(): CloudBackupPrefsState = prefsFlow.first()

    suspend fun setAutoBackupEnabled(enabled: Boolean) {
        context.cloudBackupPrefsDataStore.edit { prefs ->
            prefs[Keys.AUTO_BACKUP_ENABLED] = enabled
        }
    }

    suspend fun recordSync(
        uid: String,
        email: String,
        summaryLabel: String,
        syncedAtMillis: Long = System.currentTimeMillis()
    ) {
        context.cloudBackupPrefsDataStore.edit { prefs ->
            prefs[Keys.LAST_SYNCED_AT_MILLIS] = syncedAtMillis
            prefs[Keys.LAST_SYNCED_UID] = uid
            prefs[Keys.LAST_SYNCED_EMAIL] = email
            prefs[Keys.LAST_SYNCED_SUMMARY_LABEL] = summaryLabel
        }
    }

    suspend fun clearSyncHistory() {
        context.cloudBackupPrefsDataStore.edit { prefs ->
            prefs.remove(Keys.LAST_SYNCED_AT_MILLIS)
            prefs.remove(Keys.LAST_SYNCED_UID)
            prefs.remove(Keys.LAST_SYNCED_EMAIL)
            prefs.remove(Keys.LAST_SYNCED_SUMMARY_LABEL)
        }
    }
}
