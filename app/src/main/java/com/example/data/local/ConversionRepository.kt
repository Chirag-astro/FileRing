package com.example.data.local

import kotlinx.coroutines.flow.Flow

class ConversionRepository(private val dao: ConversionDao) {

    val recentRecords: Flow<List<ConversionRecord>> = dao.observeRecent()

    suspend fun saveRecord(record: ConversionRecord): Long = dao.insert(record)

    suspend fun deleteRecord(record: ConversionRecord) {
        dao.deleteById(record.id)
        record.existingFiles().forEach { file ->
            runCatching { file.delete() }
        }
    }

    suspend fun clearAll(records: List<ConversionRecord>) {
        dao.clearAll()
        records.forEach { rec ->
            rec.existingFiles().forEach { file ->
                runCatching { file.delete() }
            }
        }
    }
}
