package com.example.data.local

import androidx.room.Database
import androidx.room.RoomDatabase

@Database(entities = [ConversionRecord::class], version = 2, exportSchema = false)
abstract class ArcShiftDatabase : RoomDatabase() {
    abstract fun conversionDao(): ConversionDao
}
