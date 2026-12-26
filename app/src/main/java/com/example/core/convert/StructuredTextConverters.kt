package com.example.core.convert

import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import org.json.JSONArray
import org.json.JSONObject
import org.json.JSONTokener
import org.w3c.dom.Element
import org.w3c.dom.Node
import org.xml.sax.InputSource
import java.io.OutputStream
import java.io.StringReader
import javax.xml.parsers.DocumentBuilderFactory

object StructuredTextConverters {

    // ---------- CSV ----------
    fun parseCsv(input: String): List<List<String>> {
        val rows = mutableListOf<List<String>>()
        val currentRow = mutableListOf<String>()
        val field = StringBuilder()
        var inQuotes = false
        var i = 0
        val text = input.removePrefix("\uFEFF")
        while (i < text.length) {
            val c = text[i]
            when {
                inQuotes -> {
                    if (c == '"') {
                        if (i + 1 < text.length && text[i + 1] == '"') {
                            field.append('"')
                            i++
                        } else {
                            inQuotes = false
                        }
                    } else {
                        field.append(c)
                    }
                }
                c == '"' -> inQuotes = true
                c == ',' -> {
                    currentRow.add(field.toString())
                    field.clear()
                }
                c == '\r' -> {
                    if (i + 1 < text.length && text[i + 1] == '\n') i++
                    currentRow.add(field.toString())
                    field.clear()
                    if (currentRow.any { it.isNotEmpty() }) rows.add(currentRow.toList())
                    currentRow.clear()
                }
                c == '\n' -> {
                    currentRow.add(field.toString())
                    field.clear()
                    if (currentRow.any { it.isNotEmpty() }) rows.add(currentRow.toList())
                    currentRow.clear()
                }
                else -> field.append(c)
            }
            i++
        }
        if (field.isNotEmpty() || currentRow.isNotEmpty()) {
            currentRow.add(field.toString())
            if (currentRow.any { it.isNotEmpty() }) rows.add(currentRow.toList())
        }
        return rows
    }

    fun toCsvString(rows: List<List<String>>): String = buildString {
        rows.forEachIndexed { idx, row ->
            append(row.joinToString(",") { escapeCsvCell(it) })
            if (idx < rows.lastIndex) append('\n')
        }
    }

    private fun escapeCsvCell(value: String): String {
        return if (value.any { it == ',' || it == '"' || it == '\n' || it == '\r' }) {
            "\"${value.replace("\"", "\"\"")}\""
        } else {
            value
        }
    }

    fun csvToJson(csv: String): String {
        val rows = parseCsv(csv)
        if (rows.isEmpty()) return "[]"
        val headers = rows.first().mapIndexed { i, h ->
            h.trim().ifBlank { "col_${i + 1}" }
        }
        val arr = JSONArray()
        for (r in 1 until rows.size) {
            val row = rows[r]
            val obj = JSONObject()
            headers.forEachIndexed { i, key ->
                val raw = row.getOrNull(i)?.trim() ?: ""
                val typed: Any = when {
                    raw.equals("true", ignoreCase = true) -> true
                    raw.equals("false", ignoreCase = true) -> false
                    raw == "0" -> 0L
                    raw.toLongOrNull() != null && !(raw.length > 1 && raw.startsWith("0")) -> raw.toLong()
                    raw.toDoubleOrNull() != null && raw.contains('.') -> raw.toDouble()
                    else -> raw
                }
                obj.put(key, typed)
            }
            arr.put(obj)
        }
        return arr.toString(2)
    }

    fun csvToMarkdownTable(csv: String): String {
        val rows = parseCsv(csv)
        if (rows.isEmpty()) return ""
        val colCount = rows.maxOf { it.size }
        val normalized = rows.map { row ->
            List(colCount) { idx -> row.getOrNull(idx)?.replace("|", "\\|")?.trim() ?: "" }
        }
        return buildString {
            append("| ").append(normalized.first().joinToString(" | ")).append(" |\n")
            append("| ").append(List(colCount) { "---" }.joinToString(" | ")).append(" |\n")
            normalized.drop(1).forEach { row ->
                append("| ").append(row.joinToString(" | ")).append(" |\n")
            }
        }
    }

    fun csvToHtmlTable(title: String, csv: String): String {
        val rows = parseCsv(csv)
        val tableBody = buildString {
            if (rows.isNotEmpty()) {
                append("<thead><tr>")
                rows.first().forEach { append("<th>${escapeHtml(it)}</th>") }
                append("</tr></thead><tbody>")
                rows.drop(1).forEach { row ->
                    append("<tr>")
                    rows.first().indices.forEach { i ->
                        append("<td>${escapeHtml(row.getOrNull(i) ?: "")}</td>")
                    }
                    append("</tr>")
                }
                append("</tbody>")
            }
        }
        return wrapHtmlDocument(title, "<h1>${escapeHtml(title)}</h1><table>$tableBody</table>")
    }

    fun csvToXml(csv: String): String {
        val rows = parseCsv(csv)
        if (rows.isEmpty()) return "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n<rows />"
        val headers = rows.first().mapIndexed { i, h ->
            sanitizeXmlTag(h.trim().ifBlank { "col_${i + 1}" })
        }
        return buildString {
            appendLine("<?xml version=\"1.0\" encoding=\"UTF-8\"?>")
            appendLine("<rows>")
            rows.drop(1).forEach { row ->
                appendLine("  <row>")
                headers.forEachIndexed { i, tag ->
                    appendLine("    <$tag>${escapeXml(row.getOrNull(i) ?: "")}</$tag>")
                }
                appendLine("  </row>")
            }
            append("</rows>")
        }
    }

    fun csvToAlignedText(csv: String): String {
        val rows = parseCsv(csv)
        if (rows.isEmpty()) return ""
        val colCount = rows.maxOf { it.size }
        val widths = IntArray(colCount)
        rows.forEach { row ->
            for (i in 0 until colCount) {
                widths[i] = maxOf(widths[i], (row.getOrNull(i)?.length ?: 0).coerceAtMost(32))
            }
        }
        return buildString {
            rows.forEachIndexed { rIdx, row ->
                val line = (0 until colCount).joinToString("  |  ") { i ->
                    val cell = row.getOrNull(i)?.take(32) ?: ""
                    cell.padEnd(widths[i])
                }
                appendLine(line)
                if (rIdx == 0) {
                    appendLine(widths.joinToString("--+--") { "-".repeat(it) })
                }
            }
        }
    }

    /**
     * Real table grid PDF renderer with header shading, column auto-width, landscape auto-switch,
     * and full multi-page pagination.
     */
    fun writeCsvAsPdf(title: String, csv: String, out: OutputStream) {
        val rows = parseCsv(csv)
        if (rows.isEmpty()) {
            writeTextAsPdf(title, "(Empty table)", out)
            return
        }
        val colCount = rows.maxOf { it.size }.coerceAtLeast(1)
        val isLandscape = colCount >= 5
        val pageW = if (isLandscape) 842 else 595
        val pageH = if (isLandscape) 595 else 842
        val marginX = 32f
        val topY = 48f
        val bottomY = pageH - 36f
        val tableW = pageW - marginX * 2
        val colW = tableW / colCount
        val rowH = 22f

        val doc = PdfDocument()
        try {
            val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#1C1A17")
                textSize = 15f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            }
            val headerBg = Paint().apply { color = Color.parseColor("#EAE5DA") }
            val zebraBg = Paint().apply { color = Color.parseColor("#F8F6F2") }
            val borderPaint = Paint().apply {
                color = Color.parseColor("#D2CABA")
                strokeWidth = 0.7f
                style = Paint.Style.STROKE
            }
            val headerText = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#1C1A17")
                textSize = 8.8f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            }
            val cellText = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#2E2A25")
                textSize = 8.5f
                typeface = Typeface.SANS_SERIF
            }
            val footerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#8C8478")
                textSize = 8.5f
            }

            val headers = rows.first()
            val bodyRows = rows.drop(1)
            var rowIdx = 0
            var pageNum = 1

            do {
                val page = doc.startPage(PdfDocument.PageInfo.Builder(pageW, pageH, pageNum).create())
                val c = page.canvas
                c.drawColor(Color.WHITE)

                var y = topY
                if (pageNum == 1) {
                    c.drawText(title.take(72), marginX, y, titlePaint)
                    y += 18f
                }

                // Draw repeating header row on every page
                c.drawRect(marginX, y, marginX + tableW, y + rowH, headerBg)
                c.drawRect(marginX, y, marginX + tableW, y + rowH, borderPaint)
                for (col in 0 until colCount) {
                    val x = marginX + col * colW
                    if (col > 0) c.drawLine(x, y, x, y + rowH, borderPaint)
                    val label = fitText(headers.getOrNull(col).orEmpty(), headerText, colW - 8f)
                    c.drawText(label, x + 4f, y + 14.5f, headerText)
                }
                y += rowH

                while (rowIdx < bodyRows.size && y + rowH <= bottomY) {
                    val r = bodyRows[rowIdx]
                    if (rowIdx % 2 == 1) {
                        c.drawRect(marginX, y, marginX + tableW, y + rowH, zebraBg)
                    }
                    c.drawRect(marginX, y, marginX + tableW, y + rowH, borderPaint)
                    for (col in 0 until colCount) {
                        val x = marginX + col * colW
                        if (col > 0) c.drawLine(x, y, x, y + rowH, borderPaint)
                        val label = fitText(r.getOrNull(col).orEmpty(), cellText, colW - 8f)
                        c.drawText(label, x + 4f, y + 14.5f, cellText)
                    }
                    y += rowH
                    rowIdx++
                }

                c.drawText("Page $pageNum", pageW - marginX - 38f, pageH - 18f, footerPaint)
                doc.finishPage(page)
                pageNum++
            } while (rowIdx < bodyRows.size)

            doc.writeTo(out)
        } finally {
            doc.close()
        }
    }

    private fun fitText(text: String, paint: Paint, maxW: Float): String {
        val clean = text.replace('\n', ' ').trim()
        if (maxW <= 4f) return ""
        val count = paint.breakText(clean, true, maxW, null)
        return if (count < clean.length && count > 1) clean.substring(0, count - 1) + "…" else clean
    }

    // ---------- JSON ----------
    fun jsonToCsv(jsonText: String): String {
        val parsed = JSONTokener(jsonText.removePrefix("\uFEFF").trim()).nextValue()
        val objects: List<Map<String, String>> = when (parsed) {
            is JSONArray -> (0 until parsed.length()).map { idx ->
                when (val item = parsed.opt(idx)) {
                    is JSONObject -> flattenJsonObject(item)
                    JSONObject.NULL, null -> mapOf("value" to "")
                    else -> mapOf("value" to item.toString())
                }
            }
            is JSONObject -> listOf(flattenJsonObject(parsed))
            else -> listOf(mapOf("value" to parsed.toString()))
        }
        if (objects.isEmpty()) return ""
        val columns = linkedSetOf<String>()
        objects.forEach { columns.addAll(it.keys) }
        val header = columns.toList()
        val rows = mutableListOf(header)
        objects.forEach { map ->
            rows.add(header.map { key -> map[key] ?: "" })
        }
        return toCsvString(rows)
    }

    private fun flattenJsonObject(obj: JSONObject, prefix: String = ""): Map<String, String> {
        val result = linkedMapOf<String, String>()
        val keys = obj.keys()
        while (keys.hasNext()) {
            val k = keys.next()
            val fullKey = if (prefix.isEmpty()) k else "$prefix.$k"
            val value = obj.opt(k)
            when (value) {
                is JSONObject -> result.putAll(flattenJsonObject(value, fullKey))
                is JSONArray -> result[fullKey] = value.toString()
                JSONObject.NULL, null -> result[fullKey] = ""
                else -> result[fullKey] = value.toString()
            }
        }
        return result
    }

    fun jsonToXml(jsonText: String): String {
        val parsed = JSONTokener(jsonText.removePrefix("\uFEFF").trim()).nextValue()
        return buildString {
            appendLine("<?xml version=\"1.0\" encoding=\"UTF-8\"?>")
            appendJsonNodeToXml("root", parsed, this, 0)
        }
    }

    private fun appendJsonNodeToXml(tag: String, value: Any?, out: StringBuilder, indent: Int) {
        val pad = "  ".repeat(indent)
        val cleanTag = sanitizeXmlTag(tag)
        when (value) {
            is JSONObject -> {
                out.appendLine("$pad<$cleanTag>")
                val keys = value.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    appendJsonNodeToXml(k, value.opt(k), out, indent + 1)
                }
                out.appendLine("$pad</$cleanTag>")
            }
            is JSONArray -> {
                out.appendLine("$pad<$cleanTag>")
                for (i in 0 until value.length()) {
                    appendJsonNodeToXml("item", value.opt(i), out, indent + 1)
                }
                out.appendLine("$pad</$cleanTag>")
            }
            JSONObject.NULL, null -> out.appendLine("$pad<$cleanTag />")
            else -> out.appendLine("$pad<$cleanTag>${escapeXml(value.toString())}</$cleanTag>")
        }
    }

    fun jsonToPrettyText(jsonText: String): String {
        val parsed = runCatching { JSONTokener(jsonText.removePrefix("\uFEFF").trim()).nextValue() }
            .getOrNull() ?: return jsonText
        return when (parsed) {
            is JSONObject -> parsed.toString(2)
            is JSONArray -> parsed.toString(2)
            else -> parsed.toString()
        }
    }

    fun jsonToHtml(title: String, jsonText: String): String {
        val csv = runCatching { jsonToCsv(jsonText) }.getOrNull()
        if (!csv.isNullOrBlank() && jsonText.trimStart().startsWith("[")) {
            return csvToHtmlTable(title, csv)
        }
        val pretty = jsonToPrettyText(jsonText)
        return wrapHtmlDocument(title, "<h1>${escapeHtml(title)}</h1><pre>${escapeHtml(pretty)}</pre>")
    }

    // ---------- XML ----------
    fun xmlToJson(xmlText: String): String {
        val doc = parseXmlDocument(xmlText)
        val root = doc.documentElement
        val out = JSONObject()
        out.put(root.nodeName, elementToJsonValue(root))
        return out.toString(2)
    }

    fun xmlToCsv(xmlText: String): String {
        val doc = parseXmlDocument(xmlText)
        val root = doc.documentElement
        val childElements = mutableListOf<Element>()
        val children = root.childNodes
        for (i in 0 until children.length) {
            val n = children.item(i)
            if (n.nodeType == Node.ELEMENT_NODE) childElements.add(n as Element)
        }
        val records = if (childElements.isNotEmpty()) childElements else listOf(root)
        val maps = records.map { flattenElement(it) }
        val columns = linkedSetOf<String>()
        maps.forEach { columns.addAll(it.keys) }
        val headers = columns.toList()
        if (headers.isEmpty()) return ""
        val rows = mutableListOf(headers)
        maps.forEach { m -> rows.add(headers.map { m[it].orEmpty() }) }
        return toCsvString(rows)
    }

    fun prettyPrintXml(xmlText: String): String {
        val doc = runCatching { parseXmlDocument(xmlText) }.getOrNull() ?: return xmlText
        val out = StringBuilder()
        out.appendLine("<?xml version=\"1.0\" encoding=\"UTF-8\"?>")
        appendXmlNode(doc.documentElement, out, 0)
        return out.toString().trimEnd()
    }

    private fun appendXmlNode(element: Element, out: StringBuilder, indent: Int) {
        val pad = "  ".repeat(indent)
        val attrs = buildString {
            val map = element.attributes
            for (i in 0 until map.length) {
                val a = map.item(i)
                append(" ${a.nodeName}=\"${escapeXml(a.nodeValue.orEmpty())}\"")
            }
        }
        val children = mutableListOf<Element>()
        val text = StringBuilder()
        val nodes = element.childNodes
        for (i in 0 until nodes.length) {
            val n = nodes.item(i)
            when (n.nodeType) {
                Node.ELEMENT_NODE -> children.add(n as Element)
                Node.TEXT_NODE, Node.CDATA_SECTION_NODE -> {
                    val t = n.nodeValue?.trim().orEmpty()
                    if (t.isNotEmpty()) text.append(t)
                }
            }
        }
        when {
            children.isEmpty() && text.isEmpty() -> out.appendLine("$pad<${element.nodeName}$attrs />")
            children.isEmpty() -> out.appendLine("$pad<${element.nodeName}$attrs>${escapeXml(text.toString())}</${element.nodeName}>")
            else -> {
                out.appendLine("$pad<${element.nodeName}$attrs>")
                children.forEach { appendXmlNode(it, out, indent + 1) }
                if (text.isNotEmpty()) out.appendLine("$pad  ${escapeXml(text.toString())}")
                out.appendLine("$pad</${element.nodeName}>")
            }
        }
    }

    private fun flattenElement(el: Element, prefix: String = ""): Map<String, String> {
        val map = linkedMapOf<String, String>()
        val attrs = el.attributes
        for (i in 0 until attrs.length) {
            val a = attrs.item(i)
            val key = if (prefix.isEmpty()) "@${a.nodeName}" else "$prefix.@${a.nodeName}"
            map[key] = a.nodeValue.orEmpty()
        }
        val children = mutableListOf<Element>()
        val text = StringBuilder()
        val nodes = el.childNodes
        for (i in 0 until nodes.length) {
            val n = nodes.item(i)
            when (n.nodeType) {
                Node.ELEMENT_NODE -> children.add(n as Element)
                Node.TEXT_NODE, Node.CDATA_SECTION_NODE -> {
                    val t = n.nodeValue?.trim().orEmpty()
                    if (t.isNotEmpty()) text.append(t)
                }
            }
        }
        if (children.isEmpty()) {
            val key = prefix.ifEmpty { el.nodeName }
            map[key] = text.toString()
        } else {
            children.forEach { child ->
                val next = if (prefix.isEmpty()) child.nodeName else "$prefix.${child.nodeName}"
                map.putAll(flattenElement(child, next))
            }
        }
        return map
    }

    private fun parseXmlDocument(xmlText: String): org.w3c.dom.Document {
        val factory = DocumentBuilderFactory.newInstance().apply {
            runCatching { setFeature("http://apache.org/xml/features/disallow-doctype-decl", true) }
            runCatching { setFeature("http://xml.org/sax/features/external-general-entities", false) }
            runCatching { setFeature("http://xml.org/sax/features/external-parameter-entities", false) }
        }
        return factory.newDocumentBuilder().parse(InputSource(StringReader(xmlText.removePrefix("\uFEFF"))))
    }

    private fun elementToJsonValue(element: Element): Any {
        val childElements = mutableListOf<Element>()
        val textParts = StringBuilder()
        val nodes = element.childNodes
        for (i in 0 until nodes.length) {
            val n = nodes.item(i)
            when (n.nodeType) {
                Node.ELEMENT_NODE -> childElements.add(n as Element)
                Node.TEXT_NODE, Node.CDATA_SECTION_NODE -> {
                    val t = n.nodeValue?.trim().orEmpty()
                    if (t.isNotEmpty()) textParts.append(t)
                }
            }
        }
        val attrs = element.attributes
        if (childElements.isEmpty() && attrs.length == 0) {
            return textParts.toString()
        }
        val obj = JSONObject()
        for (i in 0 until attrs.length) {
            val attr = attrs.item(i)
            obj.put("@${attr.nodeName}", attr.nodeValue)
        }
        childElements.groupBy { it.nodeName }.forEach { (name, list) ->
            if (list.size == 1) {
                obj.put(name, elementToJsonValue(list.first()))
            } else {
                val arr = JSONArray()
                list.forEach { arr.put(elementToJsonValue(it)) }
                obj.put(name, arr)
            }
        }
        if (textParts.isNotEmpty()) {
            obj.put("#text", textParts.toString())
        }
        return obj
    }

    // ---------- RTF ----------
    fun rtfToPlainText(rtf: String): String {
        return rtf
            .replace(Regex("\\{\\\\[*]?\\\\(fonttbl|colortbl|stylesheet|info)[^}]*\\}"), "")
            .replace(Regex("\\\\par\\b\\s?"), "\n")
            .replace(Regex("\\\\line\\b\\s?"), "\n")
            .replace(Regex("\\\\tab\\b\\s?"), "\t")
            .replace(Regex("\\\\'([0-9a-fA-F]{2})")) { m ->
                m.groupValues[1].toInt(16).toChar().toString()
            }
            .replace(Regex("\\\\[a-zA-Z]+-?\\d*\\s?"), "")
            .replace(Regex("[{}]"), "")
            .replace(Regex("\n{3,}"), "\n\n")
            .trim()
    }

    // ---------- HTML / MARKDOWN / TEXT ----------
    fun htmlToPlainText(html: String): String {
        return html
            .replace(Regex("<script[^>]*>[\\s\\S]*?</script>", RegexOption.IGNORE_CASE), "")
            .replace(Regex("<style[^>]*>[\\s\\S]*?</style>", RegexOption.IGNORE_CASE), "")
            .replace(Regex("<br\\s*/?>", RegexOption.IGNORE_CASE), "\n")
            .replace(Regex("</(p|div|h[1-6]|li|tr|blockquote)>", RegexOption.IGNORE_CASE), "\n")
            .replace(Regex("<li[^>]*>", RegexOption.IGNORE_CASE), "• ")
            .replace(Regex("<[^>]+>"), "")
            .let(::decodeHtmlEntities)
            .replace(Regex("[ \\t]+\\n"), "\n")
            .replace(Regex("\n{3,}"), "\n\n")
            .trim()
    }

    fun htmlToMarkdown(html: String): String {
        return html
            .replace(Regex("<script[^>]*>[\\s\\S]*?</script>", RegexOption.IGNORE_CASE), "")
            .replace(Regex("<style[^>]*>[\\s\\S]*?</style>", RegexOption.IGNORE_CASE), "")
            .replace(Regex("<h1[^>]*>(.*?)</h1>", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)), "# $1\n\n")
            .replace(Regex("<h2[^>]*>(.*?)</h2>", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)), "## $1\n\n")
            .replace(Regex("<h3[^>]*>(.*?)</h3>", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)), "### $1\n\n")
            .replace(Regex("<h4[^>]*>(.*?)</h4>", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)), "#### $1\n\n")
            .replace(Regex("<(strong|b)[^>]*>(.*?)</\\1>", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)), "**$2**")
            .replace(Regex("<(em|i)[^>]*>(.*?)</\\1>", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)), "*$2*")
            .replace(Regex("<code[^>]*>(.*?)</code>", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)), "`$1`")
            .replace(Regex("<a[^>]*href=\"([^\"]+)\"[^>]*>(.*?)</a>", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)), "[$2]($1)")
            .replace(Regex("<blockquote[^>]*>(.*?)</blockquote>", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)), "> $1\n\n")
            .replace(Regex("<li[^>]*>(.*?)</li>", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)), "- $1\n")
            .replace(Regex("<hr\\s*/?>", RegexOption.IGNORE_CASE), "\n---\n")
            .replace(Regex("<br\\s*/?>", RegexOption.IGNORE_CASE), "\n")
            .replace(Regex("</p>", RegexOption.IGNORE_CASE), "\n\n")
            .replace(Regex("<[^>]+>"), "")
            .let(::decodeHtmlEntities)
            .replace(Regex("\n{3,}"), "\n\n")
            .trim()
    }

    fun markdownToPlainText(md: String): String {
        return md
            .replace(Regex("```[\\w]*\\n?"), "")
            .replace(Regex("^#{1,6}\\s+", RegexOption.MULTILINE), "")
            .replace(Regex("\\*\\*(.*?)\\*\\*"), "$1")
            .replace(Regex("\\*(.*?)\\*"), "$1")
            .replace(Regex("`([^`]+)`"), "$1")
            .replace(Regex("\\[([^]]+)]\\([^)]+\\)"), "$1")
            .replace(Regex("^>\\s+", RegexOption.MULTILINE), "")
            .replace(Regex("^---+$", RegexOption.MULTILINE), "")
            .trim()
    }

    fun markdownToHtml(title: String, md: String): String {
        val body = buildString {
            var inCode = false
            var inList = false
            md.lines().forEach { raw ->
                val line = raw.trimEnd()
                val isBullet = line.startsWith("- ") || line.startsWith("* ")
                if (!isBullet && inList) {
                    appendLine("</ul>")
                    inList = false
                }
                when {
                    line.startsWith("```") -> {
                        if (inCode) appendLine("</code></pre>")
                        else appendLine("<pre><code>")
                        inCode = !inCode
                    }
                    inCode -> appendLine(escapeHtml(line))
                    line.startsWith("#### ") -> appendLine("<h4>${formatInlineMd(line.drop(5))}</h4>")
                    line.startsWith("### ") -> appendLine("<h3>${formatInlineMd(line.drop(4))}</h3>")
                    line.startsWith("## ") -> appendLine("<h2>${formatInlineMd(line.drop(3))}</h2>")
                    line.startsWith("# ") -> appendLine("<h1>${formatInlineMd(line.drop(2))}</h1>")
                    line.matches(Regex("^---+$")) -> appendLine("<hr/>")
                    isBullet -> {
                        if (!inList) {
                            appendLine("<ul>")
                            inList = true
                        }
                        appendLine("<li>${formatInlineMd(line.drop(2))}</li>")
                    }
                    line.startsWith("> ") ->
                        appendLine("<blockquote>${formatInlineMd(line.drop(2))}</blockquote>")
                    line.isBlank() -> Unit
                    else -> appendLine("<p>${formatInlineMd(line)}</p>")
                }
            }
            if (inList) appendLine("</ul>")
            if (inCode) appendLine("</code></pre>")
        }
        return wrapHtmlDocument(title, body)
    }

    fun writeMarkdownAsPdf(title: String, md: String, out: OutputStream) {
        val doc = PdfDocument()
        try {
            val pageW = 595
            val pageH = 842
            val marginX = 44f
            val topY = 52f
            val bottomY = pageH - 40f
            val contentW = pageW - marginX * 2

            val h1Paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#1C1A17")
                textSize = 18f
                typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
            }
            val h2Paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#1C1A17")
                textSize = 13.5f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            }
            val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#2E2A25")
                textSize = 10.5f
                typeface = Typeface.SANS_SERIF
            }
            val codePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#2E2A25")
                textSize = 9.2f
                typeface = Typeface.MONOSPACE
            }
            val codeBg = Paint().apply { color = Color.parseColor("#F3F0E8") }
            val accentBar = Paint().apply { color = Color.parseColor("#D94E2A") }
            val footerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#90887C")
                textSize = 8.5f
            }

            data class StyledLine(val text: String, val style: Int) // 0=body,1=h1,2=h2,3=code,4=quote,5=space
            val items = mutableListOf<StyledLine>()
            var inCode = false
            md.lines().forEach { raw ->
                val clean = raw.trimEnd()
                when {
                    clean.startsWith("```") -> inCode = !inCode
                    inCode -> wrapLines(clean, codePaint, contentW - 16f).forEach { items.add(StyledLine(it, 3)) }
                    clean.startsWith("# ") -> {
                        wrapLines(clean.drop(2), h1Paint, contentW).forEach { items.add(StyledLine(it, 1)) }
                        items.add(StyledLine("", 5))
                    }
                    clean.startsWith("## ") || clean.startsWith("### ") -> {
                        val txt = clean.replace(Regex("^#+\\s+"), "")
                        wrapLines(txt, h2Paint, contentW).forEach { items.add(StyledLine(it, 2)) }
                    }
                    clean.startsWith("> ") -> {
                        wrapLines(stripInlineMd(clean.drop(2)), bodyPaint, contentW - 14f)
                            .forEach { items.add(StyledLine(it, 4)) }
                    }
                    clean.isBlank() -> items.add(StyledLine("", 5))
                    else -> {
                        val bulleted = if (clean.startsWith("- ") || clean.startsWith("* ")) "• ${clean.drop(2)}" else clean
                        wrapLines(stripInlineMd(bulleted), bodyPaint, contentW)
                            .forEach { items.add(StyledLine(it, 0)) }
                    }
                }
            }
            if (items.isEmpty()) items.add(StyledLine(title, 1))

            var idx = 0
            var pageNum = 1
            while (idx < items.size) {
                val page = doc.startPage(PdfDocument.PageInfo.Builder(pageW, pageH, pageNum).create())
                val c = page.canvas
                c.drawColor(Color.WHITE)
                var y = topY

                while (idx < items.size) {
                    val item = items[idx]
                    val needed = when (item.style) {
                        1 -> 26f
                        2 -> 21f
                        3 -> 14.5f
                        4 -> 16f
                        5 -> 9f
                        else -> 16f
                    }
                    if (y + needed > bottomY) break
                    when (item.style) {
                        1 -> c.drawText(item.text, marginX, y + 16f, h1Paint)
                        2 -> c.drawText(item.text, marginX, y + 13f, h2Paint)
                        3 -> {
                            c.drawRect(marginX, y, marginX + contentW, y + needed, codeBg)
                            c.drawText(item.text, marginX + 8f, y + 11f, codePaint)
                        }
                        4 -> {
                            c.drawRect(marginX, y + 1f, marginX + 2.5f, y + needed - 1f, accentBar)
                            c.drawText(item.text, marginX + 12f, y + 12f, bodyPaint)
                        }
                        0 -> c.drawText(item.text, marginX, y + 12f, bodyPaint)
                    }
                    y += needed
                    idx++
                }
                c.drawText("Page $pageNum", pageW - marginX - 38f, pageH - 18f, footerPaint)
                doc.finishPage(page)
                pageNum++
            }
            doc.writeTo(out)
        } finally {
            doc.close()
        }
    }

    fun plainTextToMarkdown(title: String, text: String): String {
        val lines = text.lines()
        return buildString {
            appendLine("# $title")
            appendLine()
            lines.forEach { line ->
                val t = line.trim()
                when {
                    t.isEmpty() -> appendLine()
                    t.startsWith("• ") -> appendLine("- ${t.drop(2)}")
                    else -> appendLine(line)
                }
            }
        }
    }

    fun plainTextToJson(text: String): String {
        val lines = text.lines().map { it.trimEnd() }.filter { it.isNotEmpty() }
        val kvPairs = lines.mapNotNull { line ->
            val idx = line.indexOf(':')
            if (idx in 1..40) line.substring(0, idx).trim() to line.substring(idx + 1).trim() else null
        }
        return if (kvPairs.size >= 2 && kvPairs.size >= lines.size / 2) {
            val obj = JSONObject()
            kvPairs.forEach { (k, v) -> obj.put(k, v) }
            obj.toString(2)
        } else {
            val obj = JSONObject()
            obj.put("lineCount", lines.size)
            val arr = JSONArray()
            lines.forEach { arr.put(it) }
            obj.put("lines", arr)
            obj.toString(2)
        }
    }

    fun plainTextToCsv(text: String): String {
        val lines = text.lines().filter { it.isNotBlank() }
        val hasTabs = lines.isNotEmpty() && lines.count { it.contains('\t') } >= lines.size / 2
        val rows = mutableListOf<List<String>>()
        if (hasTabs) {
            lines.forEach { rows.add(it.split('\t')) }
        } else {
            rows.add(listOf("line", "content"))
            lines.forEachIndexed { idx, line -> rows.add(listOf((idx + 1).toString(), line)) }
        }
        return toCsvString(rows)
    }

    fun writeTextAsPdf(title: String, text: String, out: OutputStream, monospace: Boolean = false) {
        val doc = PdfDocument()
        try {
            val pageW = 595
            val pageH = 842
            val marginX = 42f
            val topY = 52f
            val bottomY = pageH - 40f
            val contentW = pageW - marginX * 2

            val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#1C1A17")
                textSize = 15f
                typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
            }
            val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#2E2A25")
                textSize = if (monospace) 9.0f else 10.5f
                typeface = if (monospace) Typeface.MONOSPACE else Typeface.SANS_SERIF
            }
            val footerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#90887C")
                textSize = 8.5f
            }
            val lineHeight = bodyPaint.textSize * 1.48f

            val wrappedLines = mutableListOf<String>()
            text.lines().forEach { rawLine ->
                if (rawLine.isEmpty()) wrappedLines.add("")
                else wrappedLines.addAll(wrapLines(rawLine, bodyPaint, contentW))
            }
            if (wrappedLines.isEmpty()) wrappedLines.add("(Empty document)")

            var pageNum = 1
            var lineIdx = 0
            while (lineIdx < wrappedLines.size) {
                val page = doc.startPage(PdfDocument.PageInfo.Builder(pageW, pageH, pageNum).create())
                val canvas = page.canvas
                canvas.drawColor(Color.WHITE)

                var y = topY
                if (pageNum == 1) {
                    canvas.drawText(title.take(64), marginX, y, titlePaint)
                    y += 24f
                }

                while (lineIdx < wrappedLines.size && y + lineHeight <= bottomY) {
                    canvas.drawText(wrappedLines[lineIdx], marginX, y, bodyPaint)
                    y += lineHeight
                    lineIdx++
                }
                canvas.drawText("Page $pageNum", pageW - marginX - 38f, pageH - 18f, footerPaint)
                doc.finishPage(page)
                pageNum++
            }
            doc.writeTo(out)
        } finally {
            doc.close()
        }
    }

    private fun wrapLines(rawLine: String, paint: Paint, maxW: Float): List<String> {
        if (rawLine.isEmpty()) return listOf("")
        val out = mutableListOf<String>()
        var remaining = rawLine
        while (remaining.isNotEmpty()) {
            val fit = paint.breakText(remaining, true, maxW, null)
            if (fit <= 0) break
            if (fit < remaining.length) {
                val lastSpace = remaining.lastIndexOf(' ', fit)
                val cut = if (lastSpace > fit / 2) lastSpace else fit
                out.add(remaining.substring(0, cut).trimEnd())
                remaining = remaining.substring(cut).trimStart()
            } else {
                out.add(remaining)
                break
            }
        }
        return out
    }

    fun wrapHtmlDocument(title: String, bodyHtml: String): String = """
        <!DOCTYPE html>
        <html lang="en">
        <head>
          <meta charset="UTF-8" />
          <meta name="viewport" content="width=device-width, initial-scale=1.0" />
          <title>${escapeHtml(title)}</title>
          <style>
            body { font-family: -apple-system, BlinkMacSystemFont, "Segoe UI", sans-serif; background: #F3F0E8; color: #1C1A17; padding: 32px 24px; line-height: 1.65; max-width: 880px; margin: 0 auto; }
            h1, h2, h3, h4 { color: #1C1A17; letter-spacing: -0.02em; }
            table { border-collapse: collapse; width: 100%; background: #FFFFFF; border: 1px solid #DDD6C9; border-radius: 8px; overflow: hidden; }
            th, td { padding: 10px 12px; border-bottom: 1px solid #EAE5DA; text-align: left; font-size: 14px; }
            th { background: #EAE5DA; color: #1C1A17; font-weight: 600; }
            pre, code { background: #FFFFFF; border: 1px solid #DDD6C9; border-radius: 6px; padding: 12px 14px; overflow-x: auto; font-family: ui-monospace, Menlo, monospace; font-size: 13px; color: #1C1A17; }
            p code, li code { padding: 2px 5px; }
            blockquote { border-left: 3px solid #D94E2A; padding-left: 14px; color: #635D53; margin-left: 0; }
            hr { border: none; border-top: 1px solid #DDD6C9; margin: 24px 0; }
          </style>
        </head>
        <body>
          $bodyHtml
        </body>
        </html>
    """.trimIndent()

    private fun stripInlineMd(s: String): String = s
        .replace(Regex("\\*\\*(.*?)\\*\\*"), "$1")
        .replace(Regex("\\*(.*?)\\*"), "$1")
        .replace(Regex("`([^`]+)`"), "$1")
        .replace(Regex("\\[([^]]+)]\\([^)]+\\)"), "$1")

    private fun formatInlineMd(s: String): String = escapeHtml(s)
        .replace(Regex("\\*\\*(.*?)\\*\\*"), "<strong>$1</strong>")
        .replace(Regex("\\*(.*?)\\*"), "<em>$1</em>")
        .replace(Regex("`([^`]+)`"), "<code>$1</code>")
        .replace(Regex("\\[([^]]+)]\\(([^)]+)\\)"), "<a href=\"$2\" style=\"color:#D94E2A\">$1</a>")

    fun escapeHtml(s: String): String = s
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")

    private fun escapeXml(s: String): String = escapeHtml(s).replace("'", "&apos;")

    private fun decodeHtmlEntities(s: String): String {
        val named = s
            .replace("&nbsp;", " ")
            .replace("&amp;", "&")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .replace("&apos;", "'")
            .replace("&mdash;", "—")
            .replace("&ndash;", "–")
            .replace("&hellip;", "…")
        return named
            .replace(Regex("&#x([0-9a-fA-F]+);")) { m ->
                m.groupValues[1].toIntOrNull(16)?.toChar()?.toString() ?: m.value
            }
            .replace(Regex("&#(\\d+);")) { m ->
                m.groupValues[1].toIntOrNull()?.toChar()?.toString() ?: m.value
            }
    }

    private fun sanitizeXmlTag(name: String): String {
        val cleaned = name.replace(Regex("[^a-zA-Z0-9_.-]"), "_")
        return if (cleaned.isEmpty() || (!cleaned[0].isLetter() && cleaned[0] != '_')) "field_$cleaned" else cleaned
    }
}
