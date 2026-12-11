package com.example.di

import android.content.Context
import com.example.R
import com.example.data.audio.QuizAudioPlayer
import com.example.data.network.LanClientRepository
import com.example.data.network.LanSessionManager
import com.example.data.preferences.LocalTrialManager
import com.example.data.repository.ActivationRepository
import com.example.presentation.screens.display.AudienceDisplayStateHolder
import com.google.firebase.firestore.FirebaseFirestore

class AppContainer(context: Context) {
    private val appContext = context.applicationContext
    private val databaseModule = DatabaseModule(appContext)
    private val dataStoreModule = DataStoreModule(appContext)
    val repositories = RepositoryModule(appContext, databaseModule.database, dataStoreModule.settingsDataStore)
    val useCases = UseCaseModule(repositories)
    val audienceDisplayHolder = AudienceDisplayStateHolder()
    private val quizAudioPlayerLazy = lazy { QuizAudioPlayer() }
    val quizAudioPlayer: QuizAudioPlayer by quizAudioPlayerLazy
    val localTrialManager: LocalTrialManager by lazy { LocalTrialManager(appContext) }
    val localActivationManager: com.example.data.preferences.LocalActivationManager by lazy {
        com.example.data.preferences.LocalActivationManager(appContext)
    }

    val firestore: FirebaseFirestore by lazy {
        val dbId = runCatching { appContext.getString(R.string.firestore_database_id).trim() }
            .getOrDefault("ramadanquizrmdnqz")
            .ifBlank { "ramadanquizrmdnqz" }
        if (dbId == "(default)") {
            FirebaseFirestore.getInstance()
        } else {
            FirebaseFirestore.getInstance(dbId)
        }
    }

    val deviceSignatureInfo by lazy {
        com.example.security.DeviceSignatureHelper.readDeviceSignatureInfo(appContext)
    }

    val activationRepository: ActivationRepository by lazy {
        ActivationRepository(
            db = firestore,
            deviceInfoProvider = { deviceSignatureInfo }
        )
    }

    val localCloudBackupPrefs: com.example.data.preferences.LocalCloudBackupPrefs by lazy {
        com.example.data.preferences.LocalCloudBackupPrefs(appContext)
    }

    val cloudBackupRepository: com.example.data.repository.CloudBackupRepository by lazy {
        com.example.data.repository.CloudBackupRepository(
            db = firestore,
            cloudBackupDao = databaseModule.database.cloudBackupDao(),
            settingsDataStore = dataStoreModule.settingsDataStore,
            localCloudBackupPrefs = localCloudBackupPrefs,
            deviceModelProvider = { deviceSignatureInfo.deviceModel }
        )
    }

    private val lanSessionManagerLazy = lazy {
        LanSessionManager(
            audienceHolder = audienceDisplayHolder,
            audioPlayer = quizAudioPlayer,
            settingsRepository = repositories.settingsRepository
        )
    }
    val lanSessionManager: LanSessionManager by lanSessionManagerLazy

    val lanClientRepository: LanClientRepository by lazy { LanClientRepository() }

    fun releaseActiveResources() {
        if (lanSessionManagerLazy.isInitialized()) {
            runCatching { lanSessionManagerLazy.value.stopServer() }
        }
        if (quizAudioPlayerLazy.isInitialized()) {
            runCatching { quizAudioPlayerLazy.value.release() }
        }
    }
}
