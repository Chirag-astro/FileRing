package com.example.core.convert

import org.w3c.dom.Element
import org.w3c.dom.Node
import org.xml.sax.InputSource
import java.io.File
import java.io.StringReader
import java.util.zip.ZipInputStream
import javax.xml.parsers.DocumentBuilderFactory

/**
 * Pure-Android offline extractors for real content inside DOCX, XLSX, PPTX, EPUB, and ZIP containers.
 */
object OfficeAndArchiveExtractor {

    fun extractDocxParagraphs(file: File): String {
        val xml = readZipEntryText(file, "word/document.xml")
            ?: return listZipManifestText(file)
        val doc = parseSafeXml(xml) ?: return stripXmlTags(xml)
        val out = StringBuilder()
        val paragraphs = doc.getElementsByTagName("w:p")
        for (i in 0 until paragraphs.length) {
            val p = paragraphs.item(i) as? Element ?: continue
            val texts = p.getElementsByTagName("w:t")
            val line = buildString {
                for (j in 0 until texts.length) {
                    append(texts.item(j).textContent.orEmpty())
                }
            }.trim()
            if (line.isNotEmpty()) {
                out.appendLine(line)
                out.appendLine()
            }
        }
        return out.toString().trim().ifEmpty { listZipManifestText(file) }
    }

    fun extractPptxSlides(file: File): String {
        val slides = mutableListOf<Pair<Int, String>>()
        ZipInputStream(file.inputStream().buffered()).use { zis ->
            var entry = zis.nextEntry
            val regex = Regex("^ppt/slides/slide(\\d+)\\.xml$", RegexOption.IGNORE_CASE)
            while (entry != null) {
                val match = regex.matchEntire(entry.name)
                if (match != null) {
                    val idx = match.groupValues[1].toIntOrNull() ?: 0
                    val xml = zis.readBytes().toString(Charsets.UTF_8)
                    val doc = parseSafeXml(xml)
                    val text = if (doc != null) {
                        val nodes = doc.getElementsByTagName("a:t")
                        buildString {
                            for (i in 0 until nodes.length) {
                                val t = nodes.item(i).textContent?.trim().orEmpty()
                                if (t.isNotEmpty()) appendLine(t)
                            }
                        }.trim()
                    } else stripXmlTags(xml)
                    if (text.isNotEmpty()) slides.add(idx to text)
                }
                entry = zis.nextEntry
            }
        }
        if (slides.isEmpty()) return listZipManifestText(file)
        return slides.sortedBy { it.first }.joinToString("\n\n---\n\n") { (num, text) ->
            "## Slide $num\n\n$text"
        }
    }

    fun extractEpubText(file: File): String {
        val chapters = mutableListOf<Pair<String, String>>()
        ZipInputStream(file.inputStream().buffered()).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                val lower = entry.name.lowercase()
                if (!entry.isDirectory &&
                    (lower.endsWith(".xhtml") || lower.endsWith(".html") || lower.endsWith(".htm")) &&
                    !lower.contains("nav.") && !lower.contains("toc.")
                ) {
                    val raw = zis.readBytes().toString(Charsets.UTF_8)
                    val plain = StructuredTextConverters.htmlToPlainText(raw)
                    if (plain.isNotBlank()) chapters.add(entry.name to plain)
                }
                entry = zis.nextEntry
            }
        }
        if (chapters.isEmpty()) return listZipManifestText(file)
        return chapters.sortedBy { it.first }.joinToString("\n\n") { it.second }
    }

    fun extractXlsxRows(file: File): List<List<String>> {
        val sharedXml = readZipEntryText(file, "xl/sharedStrings.xml")
        val sharedStrings = mutableListOf<String>()
        if (sharedXml != null) {
            parseSafeXml(sharedXml)?.let { doc ->
                val sis = doc.getElementsByTagName("si")
                for (i in 0 until sis.length) {
                    val si = sis.item(i) as? Element ?: continue
                    val ts = si.getElementsByTagName("t")
                    sharedStrings.add(buildString {
                        for (j in 0 until ts.length) append(ts.item(j).textContent.orEmpty())
                    })
                }
            }
        }

        val sheetXml = readZipEntryText(file, "xl/worksheets/sheet1.xml")
            ?: return readZipManifestRows(file)
        val doc = parseSafeXml(sheetXml) ?: return readZipManifestRows(file)
        val rows = mutableListOf<List<String>>()
        val rowNodes = doc.getElementsByTagName("row")
        for (i in 0 until rowNodes.length) {
            val rowEl = rowNodes.item(i) as? Element ?: continue
            val cells = rowEl.getElementsByTagName("c")
            val rowMap = linkedMapOf<Int, String>()
            var maxCol = -1
            for (j in 0 until cells.length) {
                val c = cells.item(j) as? Element ?: continue
                val ref = c.getAttribute("r")
                val colIdx = columnRefToIndex(ref).takeIf { it >= 0 } ?: j
                val type = c.getAttribute("t")
                val vNode = c.getElementsByTagName("v").item(0)
                val inlineNode = c.getElementsByTagName("t").item(0)
                val value = when {
                    type == "s" && vNode != null -> {
                        val idx = vNode.textContent.toIntOrNull()
                        if (idx != null && idx in sharedStrings.indices) sharedStrings[idx] else ""
                    }
                    type == "inlineStr" && inlineNode != null -> inlineNode.textContent.orEmpty()
                    type == "b" && vNode != null -> if (vNode.textContent == "1") "true" else "false"
                    vNode != null -> vNode.textContent.orEmpty()
                    else -> ""
                }
                rowMap[colIdx] = value
                if (colIdx > maxCol) maxCol = colIdx
            }
            if (maxCol >= 0) {
                rows.add(List(maxCol + 1) { col -> rowMap[col].orEmpty() })
            }
        }
        return rows.ifEmpty { readZipManifestRows(file) }
    }

    fun readZipManifestRows(file: File): List<List<String>> {
        val rows = mutableListOf(listOf("path", "size_bytes", "compressed_bytes"))
        ZipInputStream(file.inputStream().buffered()).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                if (!entry.isDirectory) {
                    rows.add(
                        listOf(
                            entry.name,
                            entry.size.coerceAtLeast(0L).toString(),
                            entry.compressedSize.coerceAtLeast(0L).toString()
                        )
                    )
                }
                entry = zis.nextEntry
            }
        }
        return rows
    }

    private fun listZipManifestText(file: File): String =
        StructuredTextConverters.csvToAlignedText(
            StructuredTextConverters.toCsvString(readZipManifestRows(file))
        )

    private fun readZipEntryText(file: File, targetPath: String): String? {
        ZipInputStream(file.inputStream().buffered()).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                if (entry.name.equals(targetPath, ignoreCase = true)) {
                    return zis.readBytes().toString(Charsets.UTF_8)
                }
                entry = zis.nextEntry
            }
        }
        return null
    }

    private fun parseSafeXml(xml: String): org.w3c.dom.Document? = runCatching {
        val factory = DocumentBuilderFactory.newInstance().apply {
            runCatching { setFeature("http://apache.org/xml/features/disallow-doctype-decl", true) }
            runCatching { setFeature("http://xml.org/sax/features/external-general-entities", false) }
            runCatching { setFeature("http://xml.org/sax/features/external-parameter-entities", false) }
        }
        factory.newDocumentBuilder().parse(InputSource(StringReader(xml.removePrefix("\uFEFF"))))
    }.getOrNull()

    private fun stripXmlTags(xml: String): String =
        xml.replace(Regex("<[^>]+>"), " ").replace(Regex("\\s+"), " ").trim()

    private fun columnRefToIndex(ref: String): Int {
        val letters = ref.takeWhile { it.isLetter() }.uppercase()
        if (letters.isEmpty()) return -1
        var index = 0
        for (ch in letters) {
            index = index * 26 + (ch - 'A' + 1)
        }
        return index - 1
    }

    @Suppress("unused")
    private fun nodeText(node: Node?): String = node?.textContent?.trim().orEmpty()
}
