package com.example.core.detect

import android.content.Context
import android.graphics.BitmapFactory
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.provider.OpenableColumns
import com.example.core.model.DetectedFile
import com.example.core.model.FileFormat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.zip.ZipInputStream

data class SignatureMatch(
    val format: FileFormat,
    val signatureName: String,
    val hexPreview: String
)

object FileSignatureDetector {

    private const val HEADER_READ_BYTES = 4096

    /**
     * Pure JVM magic-byte & header content inspector.
     * Deliberately ignores file extensions until all binary & structural signatures are exhausted.
     */
    fun detectFromBytes(
        header: ByteArray,
        extensionHint: String = "",
        zipEntryNames: List<String> = emptyList()
    ): SignatureMatch {
        val hex = header.take(8).joinToString(" ") { "%02X".format(it) }
        if (header.isEmpty()) {
            val fallback = FileFormat.fromExtension(extensionHint) ?: FileFormat.UNKNOWN
            return SignatureMatch(fallback, "Empty stream", "00 00")
        }

        // --- Binary Magic Signatures ---
        // PNG: 89 50 4E 47 0D 0A 1A 0A
        if (header.startsWith(0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A)) {
            return SignatureMatch(FileFormat.PNG, "PNG IHDR", hex)
        }
        // JPEG: FF D8 FF
        if (header.startsWith(0xFF, 0xD8, 0xFF)) {
            return SignatureMatch(FileFormat.JPEG, "JPEG SOI", hex)
        }
        // GIF: GIF87a / GIF89a
        if (header.startsWithAscii("GIF87a") || header.startsWithAscii("GIF89a")) {
            return SignatureMatch(FileFormat.GIF, "GIF Header", hex)
        }
        // BMP: BM
        if (header.startsWith(0x42, 0x4D)) {
            return SignatureMatch(FileFormat.BMP, "BMP DIB", hex)
        }
        // ICO: 00 00 01 00
        if (header.startsWith(0x00, 0x00, 0x01, 0x00)) {
            return SignatureMatch(FileFormat.ICO, "ICO DIR", hex)
        }
        // TIFF: II*\0 or MM\0*
        if (header.startsWith(0x49, 0x49, 0x2A, 0x00) || header.startsWith(0x4D, 0x4D, 0x00, 0x2A)) {
            return SignatureMatch(FileFormat.TIFF, "TIFF IFD", hex)
        }
        // RIFF containers: WEBP / WAV
        if (header.size >= 12 && header.startsWithAscii("RIFF")) {
            val formType = String(header, 8, 4, Charsets.US_ASCII)
            when (formType) {
                "WEBP" -> return SignatureMatch(FileFormat.WEBP, "RIFF WEBP", hex)
                "WAVE" -> return SignatureMatch(FileFormat.WAV, "RIFF WAVE", hex)
            }
        }
        // ISO BMFF (ftyp at offset 4): HEIC / AVIF / MP4
        if (header.size >= 12 && String(header, 4, 4, Charsets.US_ASCII) == "ftyp") {
            val brand = String(header, 8, 4, Charsets.US_ASCII).lowercase()
            return when {
                brand.startsWith("hei") || brand == "mif1" || brand == "msf1" ->
                    SignatureMatch(FileFormat.HEIC, "ISOBMFF $brand", hex)
                brand.startsWith("avi") ->
                    SignatureMatch(FileFormat.AVIF, "ISOBMFF $brand", hex)
                brand.startsWith("mp4") || brand == "isom" || brand == "m4a " || brand == "qt  " ->
                    SignatureMatch(FileFormat.MP4, "ISOBMFF $brand", hex)
                else -> SignatureMatch(FileFormat.MP4, "ftyp $brand", hex)
            }
        }
        // PDF: %PDF-
        if (header.startsWithAscii("%PDF-")) {
            val ver = if (header.size >= 8) String(header, 5, 3, Charsets.US_ASCII) else ""
            return SignatureMatch(FileFormat.PDF, "PDF $ver".trim(), hex)
        }
        // GZIP: 1F 8B
        if (header.startsWith(0x1F, 0x8B)) {
            return SignatureMatch(FileFormat.GZIP, "GZIP Stream", hex)
        }
        // 7Z: 37 7A BC AF 27 1C
        if (header.startsWith(0x37, 0x7A, 0xBC, 0xAF, 0x27, 0x1C)) {
            return SignatureMatch(FileFormat.SEVEN_Z, "7-Zip Header", hex)
        }
        // SQLite: "SQLite format 3\0"
        if (header.startsWithAscii("SQLite format 3")) {
            return SignatureMatch(FileFormat.SQLITE, "SQLite v3", hex)
        }
        // Audio signatures
        if (header.startsWithAscii("fLaC")) {
            return SignatureMatch(FileFormat.FLAC, "FLAC Stream", hex)
        }
        if (header.startsWithAscii("OggS")) {
            return SignatureMatch(FileFormat.OGG, "Ogg Container", hex)
        }
        if (header.startsWithAscii("ID3") ||
            (header.size >= 2 && (header[0].toInt() and 0xFF) == 0xFF &&
                ((header[1].toInt() and 0xE0) == 0xE0))
        ) {
            return SignatureMatch(FileFormat.MP3, "MP3 / ID3", hex)
        }
        // ZIP-based containers (DOCX, XLSX, PPTX, EPUB, ZIP)
        if (header.startsWith(0x50, 0x4B, 0x03, 0x04) ||
            header.startsWith(0x50, 0x4B, 0x05, 0x06) ||
            header.startsWith(0x50, 0x4B, 0x07, 0x08)
        ) {
            val lower = zipEntryNames.map { it.lowercase() }
            return when {
                lower.any { it.startsWith("word/") } ->
                    SignatureMatch(FileFormat.DOCX, "OOXML Word", hex)
                lower.any { it.startsWith("xl/") } ->
                    SignatureMatch(FileFormat.XLSX, "OOXML Sheet", hex)
                lower.any { it.startsWith("ppt/") } ->
                    SignatureMatch(FileFormat.PPTX, "OOXML Slides", hex)
                lower.any { it == "mimetype" || it.contains("meta-inf/container.xml") } ->
                    SignatureMatch(FileFormat.EPUB, "EPUB Container", hex)
                else ->
                    SignatureMatch(FileFormat.ZIP, "PK Zip", hex)
            }
        }
        // RTF
        if (header.startsWithAscii("{\\rtf")) {
            return SignatureMatch(FileFormat.RTF, "RTF Header", hex)
        }

        // --- Structured Text / UTF-8 Inspection ---
        if (looksLikeUtf8Text(header)) {
            val text = decodeCleanText(header)
            val trimmed = text.trimStart()
            val lower = trimmed.lowercase()

            when {
                lower.startsWith("<!doctype html") || lower.startsWith("<html") ->
                    return SignatureMatch(FileFormat.HTML, "HTML Markup", hex)
                lower.startsWith("<svg") || (lower.startsWith("<?xml") && lower.contains("<svg")) ->
                    return SignatureMatch(FileFormat.SVG, "SVG Vector", hex)
                lower.startsWith("<?xml") ->
                    return SignatureMatch(FileFormat.XML, "XML ProLog", hex)
                looksLikeJson(trimmed) ->
                    return SignatureMatch(FileFormat.JSON, "JSON Structure", hex)
                looksLikeXml(trimmed) ->
                    return SignatureMatch(FileFormat.XML, "XML Element", hex)
                looksLikeCsv(text) ->
                    return SignatureMatch(FileFormat.CSV, "CSV Delimited", hex)
                looksLikeMarkdown(text) ->
                    return SignatureMatch(FileFormat.MARKDOWN, "Markdown Text", hex)
                else ->
                    return SignatureMatch(FileFormat.TXT, "UTF-8 Text", hex)
            }
        }

        return SignatureMatch(FileFormat.UNKNOWN, "Binary Blob", hex)
    }

    suspend fun inspectUri(context: Context, uri: Uri): DetectedFile = withContext(Dispatchers.IO) {
        val resolver = context.contentResolver
        var displayName = "shared_file"
        var reportedSize = -1L

        if (uri.scheme == "file" && uri.path != null) {
            val f = File(uri.path!!)
            displayName = f.name
            reportedSize = f.length()
        } else {
            runCatching {
                resolver.query(
                    uri,
                    arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE),
                    null,
                    null,
                    null
                )?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        if (nameIdx >= 0) {
                            cursor.getString(nameIdx)?.let { displayName = it }
                        }
                        val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                        if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) {
                            reportedSize = cursor.getLong(sizeIdx)
                        }
                    }
                }
            }
        }

        // Copy safely into local cache so multi-pass header inspection + offline conversion never lose URI grants
        val incomingDir = File(context.cacheDir, "incoming").apply { mkdirs() }
        // Clean stale incoming copies older than 2 hours
        val cutoff = System.currentTimeMillis() - 2 * 60 * 60 * 1000L
        incomingDir.listFiles()?.filter { it.lastModified() < cutoff }?.forEach { it.delete() }

        val safeName = displayName.replace(Regex("[^a-zA-Z0-9._-]"), "_").take(80)
            .ifBlank { "file" }
        val localFile = File(incomingDir, "${System.currentTimeMillis()}_$safeName")

        resolver.openInputStream(uri)?.use { input ->
            localFile.outputStream().use { output ->
                input.copyTo(output, bufferSize = 32 * 1024)
            }
        } ?: error("Unable to read selected file stream")

        val actualSize = if (localFile.exists()) localFile.length() else reportedSize.coerceAtLeast(0L)
        val header = localFile.inputStream().use { input ->
            val buf = ByteArray(HEADER_READ_BYTES)
            val read = input.read(buf)
            if (read <= 0) ByteArray(0) else buf.copyOf(read)
        }

        val ext = displayName.substringAfterLast('.', missingDelimiterValue = "")
        val zipEntries = if (header.startsWith(0x50, 0x4B, 0x03, 0x04)) {
            peekZipEntries(localFile)
        } else {
            emptyList()
        }

        val match = detectFromBytes(header, ext, zipEntries)
        val extFormat = FileFormat.fromExtension(ext)
        val mismatch = extFormat != null &&
            match.format != FileFormat.UNKNOWN &&
            !match.format.matchesExtension(ext)

        val (detailHint, pageCount) = extractDetailHint(localFile, match.format)

        DetectedFile(
            uri = uri,
            displayName = displayName,
            rawExtension = ext,
            format = match.format,
            sizeBytes = actualSize,
            magicHexPreview = match.hexPreview,
            signatureName = match.signatureName,
            isExtensionMismatch = mismatch,
            detailHint = detailHint,
            pageCount = pageCount,
            targets = match.format.validTargets(pageCount),
            localCacheFile = localFile
        )
    }

    private fun extractDetailHint(file: File, format: FileFormat): Pair<String?, Int> {
        return when (format) {
            FileFormat.PNG, FileFormat.JPEG, FileFormat.WEBP, FileFormat.BMP,
            FileFormat.GIF, FileFormat.HEIC, FileFormat.AVIF -> {
                val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                runCatching { BitmapFactory.decodeFile(file.absolutePath, opts) }
                if (opts.outWidth > 0 && opts.outHeight > 0) {
                    "${opts.outWidth}×${opts.outHeight}" to 1
                } else null to 1
            }
            FileFormat.PDF -> {
                var pages = 1
                val hint = runCatching {
                    ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                        PdfRenderer(pfd).use { renderer ->
                            pages = renderer.pageCount.coerceAtLeast(1)
                            if (pages == 1) "1 page" else "$pages pages"
                        }
                    }
                }.getOrNull()
                hint to pages
            }
            FileFormat.ZIP, FileFormat.DOCX, FileFormat.XLSX, FileFormat.PPTX, FileFormat.EPUB -> {
                val count = runCatching {
                    var n = 0
                    ZipInputStream(file.inputStream()).use { zis ->
                        while (zis.nextEntry != null && n < 500) n++
                    }
                    n
                }.getOrNull()
                (if (count != null && count > 0) "$count entries" else null) to 1
            }
            FileFormat.CSV -> {
                val lines = runCatching {
                    file.bufferedReader().useLines { it.take(5000).count { line -> line.isNotBlank() } }
                }.getOrNull()
                (if (lines != null && lines > 0) "$lines rows" else null) to 1
            }
            FileFormat.JSON, FileFormat.TXT, FileFormat.MARKDOWN, FileFormat.XML, FileFormat.HTML -> {
                val lines = runCatching {
                    file.bufferedReader().useLines { it.take(10000).count() }
                }.getOrNull()
                (if (lines != null && lines > 0) "$lines lines" else null) to 1
            }
            else -> null to 1
        }
    }

    private fun peekZipEntries(file: File): List<String> {
        val names = mutableListOf<String>()
        runCatching {
            ZipInputStream(file.inputStream()).use { zis ->
                var entry = zis.nextEntry
                var count = 0
                while (entry != null && count < 24) {
                    names.add(entry.name)
                    count++
                    entry = zis.nextEntry
                }
            }
        }
        return names
    }

    private fun ByteArray.startsWith(vararg bytes: Int): Boolean {
        if (size < bytes.size) return false
        for (i in bytes.indices) {
            if ((this[i].toInt() and 0xFF) != bytes[i]) return false
        }
        return true
    }

    private fun ByteArray.startsWithAscii(prefix: String): Boolean {
        if (size < prefix.length) return false
        for (i in prefix.indices) {
            if (this[i] != prefix[i].code.toByte()) return false
        }
        return true
    }

    private fun looksLikeUtf8Text(bytes: ByteArray): Boolean {
        val sampleLen = minOf(bytes.size, 1024)
        var nonText = 0
        for (i in 0 until sampleLen) {
            val b = bytes[i].toInt() and 0xFF
            if (b == 0x00) return false
            if (b < 0x09 || (b in 0x0E..0x1F)) nonText++
        }
        return nonText <= sampleLen / 40
    }

    private fun decodeCleanText(bytes: ByteArray): String {
        val hasBom = bytes.size >= 3 &&
            (bytes[0].toInt() and 0xFF) == 0xEF &&
            (bytes[1].toInt() and 0xFF) == 0xBB &&
            (bytes[2].toInt() and 0xFF) == 0xBF
        val offset = if (hasBom) 3 else 0
        return String(bytes, offset, bytes.size - offset, Charsets.UTF_8)
    }

    private fun looksLikeJson(trimmed: String): Boolean {
        if (trimmed.isEmpty()) return false
        val first = trimmed.first()
        if (first != '{' && first != '[') return false
        if (first == '{') {
            return trimmed.contains("\":") || trimmed.length == 2 && trimmed == "{}"
        }
        return trimmed.contains('{') || trimmed.contains('"') || trimmed.length >= 2 && trimmed.startsWith("[]")
    }

    private fun looksLikeXml(trimmed: String): Boolean {
        return trimmed.startsWith('<') && trimmed.contains('>') &&
            Regex("^<[a-zA-Z_][\\w:.-]*[\\s/>]").containsMatchIn(trimmed)
    }

    private fun looksLikeCsv(text: String): Boolean {
        val lines = text.lines().map { it.trim() }.filter { it.isNotEmpty() }.take(8)
        if (lines.size < 2) return false
        val counts = lines.map { countUnquotedCommas(it) }
        val first = counts.first()
        return first >= 1 && counts.all { it == first }
    }

    private fun countUnquotedCommas(line: String): Int {
        var inQuotes = false
        var commas = 0
        for (ch in line) {
            when (ch) {
                '"' -> inQuotes = !inQuotes
                ',' -> if (!inQuotes) commas++
            }
        }
        return commas
    }

    private fun looksLikeMarkdown(text: String): Boolean {
        val lines = text.lines().take(20)
        var score = 0
        for (line in lines) {
            val t = line.trimStart()
            if (t.startsWith("# ") || t.startsWith("## ") || t.startsWith("### ")) score += 2
            if (t.startsWith("- ") || t.startsWith("* ") || t.startsWith("> ")) score += 1
            if (t.contains("**") || t.contains("](")) score += 2
            if (t.startsWith("```")) score += 2
        }
        return score >= 3
    }
}
