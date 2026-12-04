package com.example.data.repository

import androidx.room.withTransaction
import com.example.data.local.db.AppDatabase
import com.example.data.preferences.SettingsDataStore
import com.example.domain.model.AppSettings
import com.example.domain.model.DayStatus
import com.example.domain.repository.SettingsRepository
import kotlinx.coroutines.flow.Flow

class SettingsRepositoryImpl(
    private val dataStore: SettingsDataStore,
    private val db: AppDatabase
) : SettingsRepository {

    override fun observeSettings(): Flow<AppSettings> = dataStore.settingsFlow

    override suspend fun update(transform: (AppSettings) -> AppSettings) {
        dataStore.update(transform)
    }

    override suspend fun resetSessionData(): Result<Unit> = runCatching {
        db.withTransaction {
            val sqlDb = db.openHelper.writableDatabase
            sqlDb.execSQL("DELETE FROM session_answers")
            sqlDb.execSQL("DELETE FROM score_transactions")
            sqlDb.execSQL("DELETE FROM transfers")
            sqlDb.execSQL("DELETE FROM order_submissions")

            sqlDb.execSQL(
                """
                UPDATE days
                SET status = '${DayStatus.PENDING.dbValue}',
                    current_section = 1,
                    session_axis_id = NULL,
                    started_at = NULL,
                    finished_at = NULL
                """.trimIndent()
            )
            sqlDb.execSQL("UPDATE teams SET total_points = 0")
            sqlDb.execSQL("UPDATE contestants SET total_points = 0")
            sqlDb.execSQL("UPDATE questions SET is_used = 0")
        }
    }

    override suspend fun setDarkTheme(enabled: Boolean) = dataStore.setDarkTheme(enabled)

    override suspend fun setSoundEnabled(enabled: Boolean) = dataStore.setSoundEnabled(enabled)

    override suspend fun setDefaultTimerSeconds(seconds: Int) =
        dataStore.setDefaultTimerSeconds(seconds)
}
