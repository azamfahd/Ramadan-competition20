package com.example

import android.app.Application
import com.example.di.AppContainer
import com.google.firebase.FirebaseApp

class RamadanQuizApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        runCatching {
            if (FirebaseApp.getApps(this).isEmpty()) {
                FirebaseApp.initializeApp(this)
            }
        }
        container = AppContainer(this)
    }
}
