package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import java.io.File

@Entity(tableName = "conversion_records")
data class ConversionRecord(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val sourceName: String,
    val sourceFormat: String,
    val targetFormat: String,
    val outputPath: String,
    val outputPathsJoined: String = outputPath,
    val pageCount: Int = 1,
    val outputMime: String,
    val sourceSizeBytes: Long,
    val outputSizeBytes: Long,
    val magicHex: String,
    val durationMs: Long,
    val timestamp: Long = System.currentTimeMillis()
) {
    fun existingFiles(): List<File> {
        val raw = outputPathsJoined.split("\n").filter { it.isNotBlank() }
        val list = if (raw.isNotEmpty()) raw else listOf(outputPath)
        return list.map { File(it) }.filter { it.exists() }
    }
}
