package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface ConversionDao {
    @Query("SELECT * FROM conversion_records ORDER BY timestamp DESC LIMIT 50")
    fun observeRecent(): Flow<List<ConversionRecord>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(record: ConversionRecord): Long

    @Query("DELETE FROM conversion_records WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM conversion_records")
    suspend fun clearAll()
}
