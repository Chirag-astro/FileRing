package com.example.core.convert

import android.content.Context
import android.net.Uri
import android.util.Base64
import androidx.core.content.FileProvider
import com.example.core.model.ConversionResult
import com.example.core.model.DetectedFile
import com.example.core.model.FileFormat
import com.example.core.model.FormatCategory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.util.Locale
import java.util.zip.GZIPInputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class LocalFileConverter(private val context: Context) {

    suspend fun convert(
        source: DetectedFile,
        target: FileFormat,
        jpegWebpQuality: Int = 88
    ): ConversionResult = withContext(Dispatchers.IO) {
        val startMs = System.currentTimeMillis()
        val srcFile = source.localCacheFile ?: error("Source file cache missing")
        require(srcFile.exists()) { "Source file no longer accessible" }

        val outDir = File(context.cacheDir, "converted").apply { mkdirs() }
        val cleanBase = source.baseName.replace(Regex("[^a-zA-Z0-9._-]"), "_").take(54)
            .ifBlank { "converted" }
        val stamp = System.currentTimeMillis() % 100000

        val outputFiles = mutableListOf<File>()
        var detailNote: String? = null

        fun singleOut(ext: String = target.extension): File =
            File(outDir, "${cleanBase}_$stamp.$ext").also { outputFiles.add(it) }

        when {
            // Generic ZIP packaging of source file (multi-page PDF -> PNG pages ZIP is handled below)
            target == FileFormat.ZIP && source.format != FileFormat.PDF -> {
                val outFile = singleOut("zip")
                ZipOutputStream(outFile.outputStream().buffered()).use { zos ->
                    zos.putNextEntry(ZipEntry(source.displayName))
                    srcFile.inputStream().buffered().use { it.copyTo(zos) }
                    zos.closeEntry()
                }
                detailNote = "Lossless ZIP archive"
            }

            // Image -> Image / PDF / BMP / ICO
            source.format.category == FormatCategory.IMAGE -> {
                val bmp = ImageEncoders.decodeBitmapSafely(srcFile)
                val outFile = singleOut()
                try {
                    outFile.outputStream().buffered().use { out ->
                        when (target) {
                            FileFormat.JPEG -> ImageEncoders.writeJpeg(bmp, out, jpegWebpQuality)
                            FileFormat.PNG -> ImageEncoders.writePng(bmp, out)
                            FileFormat.WEBP -> ImageEncoders.writeWebp(bmp, out, jpegWebpQuality)
                            FileFormat.BMP -> ImageEncoders.writeBmp(bmp, out)
                            FileFormat.ICO -> ImageEncoders.writeIco(bmp, out)
                            FileFormat.PDF -> ImageEncoders.writeBitmapAsPdf(bmp, out)
                            else -> error("Unsupported image target: ${target.shortLabel}")
                        }
                    }
                    detailNote = when (target) {
                        FileFormat.ICO -> "256×256 icon"
                        FileFormat.JPEG, FileFormat.WEBP -> "Q$jpegWebpQuality · ${bmp.width}×${bmp.height}"
                        else -> "${bmp.width}×${bmp.height}"
                    }
                } finally {
                    bmp.recycle()
                }
            }

            // PDF -> ALL pages converted to real JPG / PNG / WEBP / BMP files, OR ZIP of all PNG pages, OR page-1 ICO
            source.format == FileFormat.PDF -> {
                when (target) {
                    FileFormat.ZIP -> {
                        val outFile = singleOut("zip")
                        var totalPages = 0
                        ZipOutputStream(outFile.outputStream().buffered()).use { zos ->
                            totalPages = ImageEncoders.renderAllPdfPages(srcFile, 1600) { idx, _, bmp ->
                                val num = String.format(Locale.US, "%02d", idx + 1)
                                zos.putNextEntry(ZipEntry("${cleanBase}_p$num.png"))
                                ImageEncoders.writePng(bmp, zos)
                                zos.closeEntry()
                            }
                        }
                        detailNote = if (totalPages == 1) "1 PNG page archived" else "All $totalPages PNG pages archived"
                    }
                    FileFormat.ICO -> {
                        val outFile = singleOut("ico")
                        val (bmp, total) = ImageEncoders.renderPdfPageToBitmap(srcFile, 0, 1200)
                        try {
                            outFile.outputStream().buffered().use { ImageEncoders.writeIco(bmp, it) }
                        } finally {
                            bmp.recycle()
                        }
                        detailNote = if (total > 1) "Icon from page 1 of $total" else "256×256 icon"
                    }
                    FileFormat.JPEG, FileFormat.PNG, FileFormat.WEBP, FileFormat.BMP -> {
                        val totalPages = ImageEncoders.renderAllPdfPages(srcFile, 1800) { idx, total, bmp ->
                            val suffix = if (total > 1) "_p${String.format(Locale.US, "%02d", idx + 1)}" else ""
                            val pageFile = File(outDir, "${cleanBase}_${stamp}${suffix}.${target.extension}")
                            pageFile.outputStream().buffered().use { out ->
                                when (target) {
                                    FileFormat.JPEG -> ImageEncoders.writeJpeg(bmp, out, jpegWebpQuality)
                                    FileFormat.PNG -> ImageEncoders.writePng(bmp, out)
                                    FileFormat.WEBP -> ImageEncoders.writeWebp(bmp, out, jpegWebpQuality)
                                    FileFormat.BMP -> ImageEncoders.writeBmp(bmp, out)
                                    else -> Unit
                                }
                            }
                            outputFiles.add(pageFile)
                        }
                        detailNote = if (totalPages > 1) "All $totalPages pages converted" else "Single page rendered"
                    }
                    else -> error("Unsupported PDF target: ${target.shortLabel}")
                }
            }

            // JSON -> CSV / XML / HTML / TXT / PDF
            source.format == FileFormat.JSON -> {
                val raw = srcFile.readText(Charsets.UTF_8)
                val outFile = singleOut()
                when (target) {
                    FileFormat.CSV -> outFile.writeText(StructuredTextConverters.jsonToCsv(raw))
                    FileFormat.XML -> outFile.writeText(StructuredTextConverters.jsonToXml(raw))
                    FileFormat.HTML -> outFile.writeText(StructuredTextConverters.jsonToHtml(source.baseName, raw))
                    FileFormat.TXT -> outFile.writeText(StructuredTextConverters.jsonToPrettyText(raw))
                    FileFormat.PDF -> outFile.outputStream().buffered().use { out ->
                        StructuredTextConverters.writeTextAsPdf(
                            source.displayName,
                            StructuredTextConverters.jsonToPrettyText(raw),
                            out,
                            monospace = true
                        )
                    }
                    else -> error("Unsupported JSON target: ${target.shortLabel}")
                }
                detailNote = if (target == FileFormat.CSV) "Flattened table" else "Formatted locally"
            }

            // CSV -> JSON / MD / HTML / XML / PDF grid / TXT
            source.format == FileFormat.CSV -> {
                val raw = srcFile.readText(Charsets.UTF_8)
                val outFile = singleOut()
                when (target) {
                    FileFormat.JSON -> outFile.writeText(StructuredTextConverters.csvToJson(raw))
                    FileFormat.MARKDOWN -> outFile.writeText(StructuredTextConverters.csvToMarkdownTable(raw))
                    FileFormat.HTML -> outFile.writeText(StructuredTextConverters.csvToHtmlTable(source.baseName, raw))
                    FileFormat.XML -> outFile.writeText(StructuredTextConverters.csvToXml(raw))
                    FileFormat.TXT -> outFile.writeText(StructuredTextConverters.csvToAlignedText(raw))
                    FileFormat.PDF -> outFile.outputStream().buffered().use { out ->
                        StructuredTextConverters.writeCsvAsPdf(source.displayName, raw, out)
                    }
                    else -> error("Unsupported CSV target: ${target.shortLabel}")
                }
                val rowCount = (StructuredTextConverters.parseCsv(raw).size - 1).coerceAtLeast(0)
                detailNote = "$rowCount rows converted"
            }

            // XML / SVG
            source.format == FileFormat.XML || source.format == FileFormat.SVG -> {
                val raw = srcFile.readText(Charsets.UTF_8)
                val outFile = singleOut()
                when (target) {
                    FileFormat.JSON -> outFile.writeText(StructuredTextConverters.xmlToJson(raw))
                    FileFormat.CSV -> outFile.writeText(StructuredTextConverters.xmlToCsv(raw))
                    FileFormat.HTML -> {
                        val content = if (source.format == FileFormat.SVG) {
                            StructuredTextConverters.wrapHtmlDocument(
                                source.baseName,
                                "<div style=\"text-align:center;background:#fff;padding:24px;border-radius:10px\">$raw</div>"
                            )
                        } else {
                            StructuredTextConverters.wrapHtmlDocument(
                                source.baseName,
                                "<pre>${StructuredTextConverters.escapeHtml(StructuredTextConverters.prettyPrintXml(raw))}</pre>"
                            )
                        }
                        outFile.writeText(content)
                    }
                    FileFormat.XML -> outFile.writeText(StructuredTextConverters.prettyPrintXml(raw))
                    FileFormat.TXT -> outFile.writeText(StructuredTextConverters.prettyPrintXml(raw))
                    FileFormat.PDF -> outFile.outputStream().buffered().use { out ->
                        StructuredTextConverters.writeTextAsPdf(
                            source.displayName,
                            StructuredTextConverters.prettyPrintXml(raw),
                            out,
                            monospace = true
                        )
                    }
                    else -> error("Unsupported XML/SVG target: ${target.shortLabel}")
                }
            }

            // HTML -> MD / TXT / PDF
            source.format == FileFormat.HTML -> {
                val raw = srcFile.readText(Charsets.UTF_8)
                val outFile = singleOut()
                when (target) {
                    FileFormat.MARKDOWN -> outFile.writeText(StructuredTextConverters.htmlToMarkdown(raw))
                    FileFormat.TXT -> outFile.writeText(StructuredTextConverters.htmlToPlainText(raw))
                    FileFormat.PDF -> outFile.outputStream().buffered().use { out ->
                        StructuredTextConverters.writeMarkdownAsPdf(
                            source.baseName,
                            StructuredTextConverters.htmlToMarkdown(raw),
                            out
                        )
                    }
                    else -> error("Unsupported HTML target: ${target.shortLabel}")
                }
            }

            // Markdown -> HTML / styled PDF / TXT
            source.format == FileFormat.MARKDOWN -> {
                val raw = srcFile.readText(Charsets.UTF_8)
                val outFile = singleOut()
                when (target) {
                    FileFormat.HTML -> outFile.writeText(StructuredTextConverters.markdownToHtml(source.baseName, raw))
                    FileFormat.TXT -> outFile.writeText(StructuredTextConverters.markdownToPlainText(raw))
                    FileFormat.PDF -> outFile.outputStream().buffered().use { out ->
                        StructuredTextConverters.writeMarkdownAsPdf(source.baseName, raw, out)
                    }
                    else -> error("Unsupported Markdown target: ${target.shortLabel}")
                }
            }

            // Plain text / RTF -> PDF / HTML / MD / JSON / CSV
            source.format == FileFormat.TXT || source.format == FileFormat.RTF -> {
                val rawInput = srcFile.readText(Charsets.UTF_8)
                val text = if (source.format == FileFormat.RTF) {
                    StructuredTextConverters.rtfToPlainText(rawInput)
                } else rawInput
                val outFile = singleOut()
                when (target) {
                    FileFormat.PDF -> outFile.outputStream().buffered().use { out ->
                        StructuredTextConverters.writeTextAsPdf(source.baseName, text, out)
                    }
                    FileFormat.HTML -> outFile.writeText(
                        StructuredTextConverters.wrapHtmlDocument(
                            source.baseName,
                            "<h1>${StructuredTextConverters.escapeHtml(source.baseName)}</h1>" +
                                text.split(Regex("\n{2,}")).joinToString("") { p ->
                                    "<p>${StructuredTextConverters.escapeHtml(p).replace("\n", "<br/>")}</p>"
                                }
                        )
                    )
                    FileFormat.MARKDOWN -> outFile.writeText(
                        StructuredTextConverters.plainTextToMarkdown(source.baseName, text)
                    )
                    FileFormat.JSON -> outFile.writeText(StructuredTextConverters.plainTextToJson(text))
                    FileFormat.CSV -> outFile.writeText(StructuredTextConverters.plainTextToCsv(text))
                    else -> error("Unsupported text target: ${target.shortLabel}")
                }
            }

            // DOCX / PPTX / EPUB -> real extracted document text!
            source.format == FileFormat.DOCX ||
                source.format == FileFormat.PPTX ||
                source.format == FileFormat.EPUB -> {
                val extracted = when (source.format) {
                    FileFormat.DOCX -> OfficeAndArchiveExtractor.extractDocxParagraphs(srcFile)
                    FileFormat.PPTX -> OfficeAndArchiveExtractor.extractPptxSlides(srcFile)
                    else -> OfficeAndArchiveExtractor.extractEpubText(srcFile)
                }
                val outFile = singleOut()
                when (target) {
                    FileFormat.TXT -> outFile.writeText(extracted)
                    FileFormat.MARKDOWN -> outFile.writeText(
                        StructuredTextConverters.plainTextToMarkdown(source.baseName, extracted)
                    )
                    FileFormat.HTML -> outFile.writeText(
                        StructuredTextConverters.markdownToHtml(source.baseName, extracted)
                    )
                    FileFormat.PDF -> outFile.outputStream().buffered().use { out ->
                        StructuredTextConverters.writeMarkdownAsPdf(source.baseName, extracted, out)
                    }
                    FileFormat.JSON -> outFile.writeText(StructuredTextConverters.plainTextToJson(extracted))
                    else -> error("Unsupported document target: ${target.shortLabel}")
                }
                detailNote = "Extracted ${source.format.shortLabel} content"
            }

            // XLSX -> real extracted sheet rows!
            source.format == FileFormat.XLSX -> {
                val rows = OfficeAndArchiveExtractor.extractXlsxRows(srcFile)
                val csv = StructuredTextConverters.toCsvString(rows)
                val outFile = singleOut()
                when (target) {
                    FileFormat.CSV -> outFile.writeText(csv)
                    FileFormat.JSON -> outFile.writeText(StructuredTextConverters.csvToJson(csv))
                    FileFormat.HTML -> outFile.writeText(StructuredTextConverters.csvToHtmlTable(source.baseName, csv))
                    FileFormat.TXT -> outFile.writeText(StructuredTextConverters.csvToAlignedText(csv))
                    FileFormat.PDF -> outFile.outputStream().buffered().use { out ->
                        StructuredTextConverters.writeCsvAsPdf(source.displayName, csv, out)
                    }
                    else -> error("Unsupported spreadsheet target: ${target.shortLabel}")
                }
                detailNote = "${rows.size} rows extracted"
            }

            // Plain ZIP -> accurate entry manifest
            source.format == FileFormat.ZIP -> {
                val rows = OfficeAndArchiveExtractor.readZipManifestRows(srcFile)
                val csv = StructuredTextConverters.toCsvString(rows)
                val outFile = singleOut()
                when (target) {
                    FileFormat.CSV -> outFile.writeText(csv)
                    FileFormat.JSON -> outFile.writeText(StructuredTextConverters.csvToJson(csv))
                    FileFormat.HTML -> outFile.writeText(StructuredTextConverters.csvToHtmlTable("${source.displayName} contents", csv))
                    FileFormat.TXT -> outFile.writeText(StructuredTextConverters.csvToAlignedText(csv))
                    FileFormat.PDF -> outFile.outputStream().buffered().use { out ->
                        StructuredTextConverters.writeCsvAsPdf("${source.displayName} contents", csv, out)
                    }
                    else -> error("Unsupported archive target: ${target.shortLabel}")
                }
                detailNote = "${(rows.size - 1).coerceAtLeast(0)} files indexed"
            }

            // GZIP decompression
            source.format == FileFormat.GZIP && (target == FileFormat.RAW || target == FileFormat.TXT) -> {
                val innerName = source.displayName.removeSuffix(".gz").removeSuffix(".gzip")
                val outExt = if (target == FileFormat.TXT) "txt" else {
                    innerName.substringAfterLast('.', "bin").takeIf { it.isNotBlank() && it != innerName } ?: "bin"
                }
                val outFile = singleOut(outExt)
                GZIPInputStream(srcFile.inputStream().buffered()).use { gz ->
                    outFile.outputStream().buffered().use { gz.copyTo(it) }
                }
                detailNote = "Decompressed GZip stream"
            }

            // Binary / Media inspection exports
            target == FileFormat.BASE64 -> {
                val outFile = singleOut("b64.txt")
                outFile.writeText(Base64.encodeToString(srcFile.readBytes(), Base64.DEFAULT))
                detailNote = "Base64 encoded"
            }

            target == FileFormat.JSON -> {
                val outFile = singleOut("json")
                val obj = JSONObject().apply {
                    put("fileName", source.displayName)
                    put("detectedFormat", source.format.shortLabel)
                    put("signature", source.signatureName)
                    put("headerHex", source.magicHexPreview)
                    put("sizeBytes", source.sizeBytes)
                    put("extensionMismatch", source.isExtensionMismatch)
                }
                outFile.writeText(obj.toString(2))
                detailNote = "File header JSON"
            }

            target == FileFormat.TXT -> {
                val outFile = singleOut("txt")
                outFile.writeText(buildHexDumpReport(source, srcFile))
                detailNote = "Hex header dump"
            }

            target == FileFormat.PDF -> {
                val outFile = singleOut("pdf")
                outFile.outputStream().buffered().use { out ->
                    StructuredTextConverters.writeTextAsPdf(
                        "${source.displayName} report",
                        buildHexDumpReport(source, srcFile),
                        out,
                        monospace = true
                    )
                }
                detailNote = "Header PDF report"
            }

            else -> error("Conversion ${source.format.shortLabel} → ${target.shortLabel} is unavailable")
        }

        val uris: List<Uri> = outputFiles.map { file ->
            FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        }
        val totalOutputBytes = outputFiles.sumOf { it.length() }

        ConversionResult(
            sourceName = source.displayName,
            sourceFormat = source.format,
            targetFormat = target,
            sourceSizeBytes = source.sizeBytes,
            outputFiles = outputFiles,
            outputUris = uris,
            outputSizeBytes = totalOutputBytes,
            durationMs = (System.currentTimeMillis() - startMs).coerceAtLeast(1L),
            detailNote = detailNote,
            magicHex = source.magicHexPreview
        )
    }

    private fun buildHexDumpReport(source: DetectedFile, file: File): String = buildString {
        appendLine("FileRing Local Header Report")
        appendLine("------------------------")
        appendLine("Name      : ${source.displayName}")
        appendLine("Format    : ${source.format.shortLabel} (${source.signatureName})")
        appendLine("Size      : ${source.sizeBytes} bytes")
        appendLine("Header    : ${source.magicHexPreview}")
        appendLine("Mismatch  : ${source.isExtensionMismatch}")
        appendLine()
        appendLine("First 256 bytes:")
        val sample = file.inputStream().use { input ->
            val buf = ByteArray(256)
            val n = input.read(buf)
            if (n <= 0) ByteArray(0) else buf.copyOf(n)
        }
        for (offset in sample.indices step 16) {
            val slice = sample.copyOfRange(offset, minOf(offset + 16, sample.size))
            val hex = slice.joinToString(" ") { "%02X".format(it) }.padEnd(47)
            val ascii = slice.joinToString("") { b ->
                val v = b.toInt() and 0xFF
                if (v in 32..126) v.toChar().toString() else "."
            }
            appendLine("%04X  %s  %s".format(offset, hex, ascii))
        }
    }
}
