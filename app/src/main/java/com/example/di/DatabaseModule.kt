package com.example.di

import android.content.Context
import androidx.room.Room
import com.example.data.local.db.AppDatabase
import com.example.data.local.db.DatabaseSeeder
import com.example.data.local.db.Migrations

class DatabaseModule(context: Context) {
    val database: AppDatabase = Room.databaseBuilder(
        context.applicationContext,
        AppDatabase::class.java,
        "ramadan_quiz.db"
    )
        .addMigrations(*Migrations.ALL)
        .addCallback(DatabaseSeeder())
        .build()
}
