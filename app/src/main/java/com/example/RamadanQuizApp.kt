package com.example

import android.app.Application
import android.util.Log
import com.example.di.AppContainer
import com.google.firebase.FirebaseApp

class RamadanQuizApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        val previousHandler = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            Log.e("RamadanQuizApp", "Uncaught exception on thread ${thread.name}", throwable)
            previousHandler?.uncaughtException(thread, throwable)
        }
        runCatching {
            if (FirebaseApp.getApps(this).isEmpty()) {
                FirebaseApp.initializeApp(this)
            }
        }.onFailure { err ->
            Log.e("RamadanQuizApp", "Firebase initialization failed safely", err)
        }
        container = AppContainer(this)
    }
}
