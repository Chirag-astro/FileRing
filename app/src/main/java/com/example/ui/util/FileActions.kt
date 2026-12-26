package com.example.ui.util

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import android.widget.Toast
import androidx.core.content.FileProvider
import com.example.R
import java.io.File
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlin.math.abs

object FileActions {

    fun formatBytes(bytes: Long): String {
        if (bytes < 1024L) return "$bytes B"
        val kb = bytes / 1024.0
        if (kb < 1024.0) return String.format(Locale.US, "%.0f KB", kb)
        val mb = kb / 1024.0
        if (mb < 1024.0) return String.format(Locale.US, "%.1f MB", mb)
        return String.format(Locale.US, "%.2f GB", mb / 1024.0)
    }

    fun formatDelta(sourceBytes: Long, outputBytes: Long): String {
        if (sourceBytes <= 0L) return ""
        val pct = (((outputBytes - sourceBytes).toDouble() / sourceBytes) * 100.0).toInt()
        return when {
            pct < 0 -> "${pct}%"
            pct > 0 -> "+${pct}%"
            else -> "0%"
        }
    }

    fun formatRelativeTime(timestampMs: Long): String {
        val diff = abs(System.currentTimeMillis() - timestampMs)
        val min = diff / 60_000L
        val hr = diff / 3_600_000L
        val day = diff / 86_400_000L
        return when {
            min < 1 -> "Just now"
            min < 60 -> "${min}m ago"
            hr < 24 -> "${hr}h ago"
            else -> "${day}d ago"
        }
    }

    fun uriForFile(context: Context, file: File): Uri =
        FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)

    fun shareFiles(context: Context, uris: List<Uri>, mimeType: String) {
        if (uris.isEmpty()) return
        val intent = if (uris.size == 1) {
            Intent(Intent.ACTION_SEND).apply {
                type = mimeType
                putExtra(Intent.EXTRA_STREAM, uris.first())
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        } else {
            Intent(Intent.ACTION_SEND_MULTIPLE).apply {
                type = mimeType
                putParcelableArrayListExtra(Intent.EXTRA_STREAM, ArrayList(uris))
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        }
        val chooser = Intent.createChooser(intent, context.getString(R.string.share_chooser_title))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { context.startActivity(chooser) }
    }

    fun openFile(context: Context, uri: Uri, mimeType: String) {
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, mimeType)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try {
            context.startActivity(
                Intent.createChooser(intent, context.getString(R.string.open_chooser_title))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(context, context.getString(R.string.no_viewer_toast), Toast.LENGTH_SHORT).show()
        }
    }

    fun copyFileToUri(context: Context, source: File, destUri: Uri): Boolean {
        return runCatching {
            context.contentResolver.openOutputStream(destUri)?.use { out ->
                source.inputStream().buffered().use { it.copyTo(out) }
            } ?: return false
            true
        }.getOrDefault(false)
    }

    fun copyFilesToTreeUri(
        context: Context,
        files: List<File>,
        mimeType: String,
        treeUri: Uri
    ): Int {
        val resolver = context.contentResolver
        val treeDocId = DocumentsContract.getTreeDocumentId(treeUri)
        val parentUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, treeDocId)
        var saved = 0
        files.forEach { file ->
            runCatching {
                val createdUri = DocumentsContract.createDocument(
                    resolver,
                    parentUri,
                    mimeType,
                    file.name
                )
                if (createdUri != null && copyFileToUri(context, file, createdUri)) {
                    saved++
                }
            }
        }
        return saved
    }

    fun zipFilesToUri(context: Context, files: List<File>, destUri: Uri): Boolean {
        return runCatching {
            context.contentResolver.openOutputStream(destUri)?.use { out ->
                ZipOutputStream(out.buffered()).use { zos ->
                    files.forEach { file ->
                        if (file.exists()) {
                            zos.putNextEntry(ZipEntry(file.name))
                            file.inputStream().buffered().use { it.copyTo(zos) }
                            zos.closeEntry()
                        }
                    }
                }
            } ?: return false
            true
        }.getOrDefault(false)
    }
}
