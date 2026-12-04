package com.example.di

import android.content.Context

class AppContainer(context: Context) {
    private val appContext = context.applicationContext
    private val databaseModule = DatabaseModule(appContext)
    private val dataStoreModule = DataStoreModule(appContext)
    val repositories = RepositoryModule(appContext, databaseModule.database, dataStoreModule.settingsDataStore)
    val useCases = UseCaseModule(repositories)
}
