package com.example.di

import android.content.Context
import com.example.data.audio.QuizAudioPlayer
import com.example.data.network.LanClientRepository
import com.example.data.network.LanSessionManager
import com.example.presentation.screens.display.AudienceDisplayStateHolder

class AppContainer(context: Context) {
    private val appContext = context.applicationContext
    private val databaseModule = DatabaseModule(appContext)
    private val dataStoreModule = DataStoreModule(appContext)
    val repositories = RepositoryModule(appContext, databaseModule.database, dataStoreModule.settingsDataStore)
    val useCases = UseCaseModule(repositories)
    val audienceDisplayHolder = AudienceDisplayStateHolder()
    private val quizAudioPlayerLazy = lazy { QuizAudioPlayer() }
    val quizAudioPlayer: QuizAudioPlayer by quizAudioPlayerLazy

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
