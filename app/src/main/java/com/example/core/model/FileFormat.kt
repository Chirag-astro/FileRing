package com.example.core.model

enum class FormatCategory {
    IMAGE,
    DOCUMENT,
    DATA,
    ARCHIVE,
    BINARY
}

enum class FileFormat(
    val shortLabel: String,
    val extension: String,
    val mimeType: String,
    val category: FormatCategory,
    val description: String
) {
    PNG("PNG", "png", "image/png", FormatCategory.IMAGE, "Lossless image"),
    JPEG("JPG", "jpg", "image/jpeg", FormatCategory.IMAGE, "Compact photo"),
    WEBP("WEBP", "webp", "image/webp", FormatCategory.IMAGE, "Web image"),
    BMP("BMP", "bmp", "image/bmp", FormatCategory.IMAGE, "Raw bitmap"),
    ICO("ICO", "ico", "image/x-icon", FormatCategory.IMAGE, "Icon container"),
    GIF("GIF", "gif", "image/gif", FormatCategory.IMAGE, "Graphics format"),
    HEIC("HEIC", "heic", "image/heic", FormatCategory.IMAGE, "High-efficiency"),
    AVIF("AVIF", "avif", "image/avif", FormatCategory.IMAGE, "AV1 image"),
    TIFF("TIFF", "tiff", "image/tiff", FormatCategory.IMAGE, "Tagged image"),
    PDF("PDF", "pdf", "application/pdf", FormatCategory.DOCUMENT, "Document"),
    JSON("JSON", "json", "application/json", FormatCategory.DATA, "Structured data"),
    CSV("CSV", "csv", "text/csv", FormatCategory.DATA, "Table rows"),
    XML("XML", "xml", "application/xml", FormatCategory.DATA, "Markup tree"),
    SVG("SVG", "svg", "image/svg+xml", FormatCategory.DATA, "Vector markup"),
    HTML("HTML", "html", "text/html", FormatCategory.DOCUMENT, "Web page"),
    MARKDOWN("MD", "md", "text/markdown", FormatCategory.DOCUMENT, "Markdown"),
    TXT("TXT", "txt", "text/plain", FormatCategory.DOCUMENT, "Plain text"),
    RTF("RTF", "rtf", "application/rtf", FormatCategory.DOCUMENT, "Rich text"),
    ZIP("ZIP", "zip", "application/zip", FormatCategory.ARCHIVE, "Archive"),
    GZIP("GZ", "gz", "application/gzip", FormatCategory.ARCHIVE, "GZip stream"),
    SEVEN_Z("7Z", "7z", "application/x-7z-compressed", FormatCategory.ARCHIVE, "7-Zip archive"),
    DOCX("DOCX", "docx", "application/vnd.openxmlformats-officedocument.wordprocessingml.document", FormatCategory.DOCUMENT, "Word document"),
    XLSX("XLSX", "xlsx", "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", FormatCategory.DOCUMENT, "Spreadsheet"),
    PPTX("PPTX", "pptx", "application/vnd.openxmlformats-officedocument.presentationml.presentation", FormatCategory.DOCUMENT, "Slide deck"),
    EPUB("EPUB", "epub", "application/epub+zip", FormatCategory.DOCUMENT, "E-book"),
    MP3("MP3", "mp3", "audio/mpeg", FormatCategory.BINARY, "Audio file"),
    WAV("WAV", "wav", "audio/wav", FormatCategory.BINARY, "Wave audio"),
    OGG("OGG", "ogg", "audio/ogg", FormatCategory.BINARY, "Ogg media"),
    FLAC("FLAC", "flac", "audio/flac", FormatCategory.BINARY, "Lossless audio"),
    MP4("MP4", "mp4", "video/mp4", FormatCategory.BINARY, "Video file"),
    SQLITE("DB", "sqlite", "application/x-sqlite3", FormatCategory.BINARY, "SQLite DB"),
    BASE64("B64", "b64.txt", "text/plain", FormatCategory.DATA, "Base64 text"),
    RAW("RAW", "bin", "application/octet-stream", FormatCategory.BINARY, "Extracted file"),
    UNKNOWN("BIN", "bin", "application/octet-stream", FormatCategory.BINARY, "Binary file");

    fun matchesExtension(ext: String): Boolean {
        val clean = ext.lowercase().trimStart('.')
        if (clean.isEmpty()) return false
        return when (this) {
            JPEG -> clean == "jpg" || clean == "jpeg" || clean == "jpe"
            TIFF -> clean == "tif" || clean == "tiff"
            MARKDOWN -> clean == "md" || clean == "markdown"
            HTML -> clean == "htm" || clean == "html"
            HEIC -> clean == "heic" || clean == "heif"
            GZIP -> clean == "gz" || clean == "gzip"
            SQLITE -> clean == "db" || clean == "sqlite" || clean == "sqlite3"
            TXT -> clean == "txt" || clean == "log" || clean == "text"
            else -> clean == extension.lowercase()
        }
    }

    /**
     * Only genuine, verified 100% offline conversion targets for each detected source format.
     */
    fun validTargets(pageCount: Int = 1): List<FileFormat> = when (this) {
        PNG -> listOf(WEBP, JPEG, PDF, BMP, ICO, ZIP)
        JPEG -> listOf(WEBP, PNG, PDF, BMP, ICO, ZIP)
        WEBP -> listOf(PNG, JPEG, PDF, BMP, ICO, ZIP)
        BMP -> listOf(WEBP, PNG, JPEG, PDF, ICO, ZIP)
        ICO -> listOf(PNG, WEBP, JPEG, BMP, PDF)
        GIF, HEIC, AVIF -> listOf(PNG, JPEG, WEBP, PDF, BMP, ZIP)
        // TIFF decoding varies across Android OEM codecs; expose guaranteed offline exports
        TIFF -> listOf(ZIP, BASE64, JSON, TXT, PDF)
        PDF -> if (pageCount > 1) {
            listOf(JPEG, PNG, WEBP, ZIP, BMP, ICO)
        } else {
            listOf(JPEG, PNG, WEBP, BMP, ICO, ZIP)
        }
        JSON -> listOf(CSV, XML, HTML, TXT, PDF, ZIP)
        CSV -> listOf(JSON, MARKDOWN, HTML, XML, PDF, TXT)
        XML -> listOf(JSON, CSV, HTML, TXT, PDF, ZIP)
        SVG -> listOf(HTML, XML, TXT, JSON, ZIP)
        HTML -> listOf(MARKDOWN, TXT, PDF, ZIP)
        MARKDOWN -> listOf(HTML, PDF, TXT, ZIP)
        TXT, RTF -> listOf(PDF, HTML, MARKDOWN, JSON, CSV, ZIP)
        DOCX, PPTX, EPUB -> listOf(TXT, MARKDOWN, HTML, PDF, JSON)
        XLSX -> listOf(CSV, JSON, HTML, PDF, TXT)
        ZIP -> listOf(JSON, CSV, HTML, TXT, PDF)
        GZIP -> listOf(RAW, TXT, ZIP, BASE64)
        SEVEN_Z, MP3, WAV, OGG, FLAC, MP4, SQLITE, UNKNOWN, RAW, BASE64 ->
            listOf(ZIP, BASE64, TXT, JSON, PDF)
    }

    companion object {
        fun fromExtension(ext: String): FileFormat? {
            val clean = ext.lowercase().trimStart('.')
            if (clean.isEmpty()) return null
            return entries.firstOrNull { it.matchesExtension(clean) }
        }
    }
}
