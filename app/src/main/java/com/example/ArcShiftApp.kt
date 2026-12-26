package com.example

import android.app.Application
import androidx.room.Room
import com.example.core.convert.LocalFileConverter
import com.example.core.haptics.ArcHaptics
import com.example.data.local.ArcShiftDatabase
import com.example.data.local.ConversionRepository
import com.example.data.local.PreferencesRepository

class AppContainer(application: Application) {
    private val database: ArcShiftDatabase = Room.databaseBuilder(
        application,
        ArcShiftDatabase::class.java,
        "dial_local.db"
    ).fallbackToDestructiveMigration(true).build()

    val conversionRepository = ConversionRepository(database.conversionDao())
    val preferencesRepository = PreferencesRepository(application)
    val fileConverter = LocalFileConverter(application)
    val haptics = ArcHaptics(application)
}

class ArcShiftApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
