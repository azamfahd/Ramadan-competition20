package com.example.di

import android.content.Context
import com.example.data.preferences.SettingsDataStore

class DataStoreModule(context: Context) {
    val settingsDataStore = SettingsDataStore(context.applicationContext)
}
