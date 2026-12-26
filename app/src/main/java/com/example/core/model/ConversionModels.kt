package com.example.core.model

import android.net.Uri
import java.io.File

data class DetectedFile(
    val uri: Uri,
    val displayName: String,
    val rawExtension: String,
    val format: FileFormat,
    val sizeBytes: Long,
    val magicHexPreview: String,
    val signatureName: String,
    val isExtensionMismatch: Boolean,
    val detailHint: String? = null,
    val pageCount: Int = 1,
    val targets: List<FileFormat> = format.validTargets(pageCount),
    val localCacheFile: File? = null
) {
    val baseName: String
        get() {
            val dot = displayName.lastIndexOf('.')
            return if (dot > 0) displayName.substring(0, dot) else displayName
        }

    val mismatchExplanation: String?
        get() = if (isExtensionMismatch && rawExtension.isNotBlank()) {
            ".${rawExtension.lowercase()} → ${format.shortLabel}"
        } else null
}

data class ConversionResult(
    val sourceName: String,
    val sourceFormat: FileFormat,
    val targetFormat: FileFormat,
    val sourceSizeBytes: Long,
    val outputFiles: List<File>,
    val outputUris: List<Uri>,
    val outputSizeBytes: Long,
    val durationMs: Long,
    val detailNote: String? = null,
    val magicHex: String = ""
) {
    val outputFile: File
        get() = outputFiles.first()

    val outputUri: Uri
        get() = outputUris.first()

    val pageCount: Int
        get() = outputFiles.size

    val isBatch: Boolean
        get() = outputFiles.size > 1

    val deltaPercent: Int
        get() {
            if (sourceSizeBytes <= 0L) return 0
            return (((outputSizeBytes - sourceSizeBytes).toDouble() / sourceSizeBytes) * 100.0).toInt()
        }
}
