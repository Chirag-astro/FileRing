package com.example

import android.app.Application
import androidx.room.Room
import com.example.core.convert.LocalFileConverter
import com.example.core.haptics.RingHaptics
import com.example.data.local.ConversionRepository
import com.example.data.local.FileRingDatabase
import com.example.data.local.PreferencesRepository

class AppContainer(application: Application) {
    private val database: FileRingDatabase = Room.databaseBuilder(
        application,
        FileRingDatabase::class.java,
        "filering_local.db"
    ).fallbackToDestructiveMigration(true).build()

    val conversionRepository = ConversionRepository(database.conversionDao())
    val preferencesRepository = PreferencesRepository(application)
    val fileConverter = LocalFileConverter(application)
    val haptics = RingHaptics(application)
}

class FileRingApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
