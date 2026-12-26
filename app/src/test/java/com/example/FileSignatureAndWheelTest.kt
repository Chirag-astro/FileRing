package com.example

import com.example.core.convert.StructuredTextConverters
import com.example.core.detect.FileSignatureDetector
import com.example.core.model.FileFormat
import com.example.ui.radial.RadialWheelGeometry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class FileSignatureAndWheelTest {

    @Test
    fun detectsRealJpegEvenWhenNamedPng() {
        val jpegBytes = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0xE0.toByte(), 0x00, 0x10)
        assertEquals(FileFormat.JPEG, FileSignatureDetector.detectFromBytes(jpegBytes, extensionHint = "png").format)
    }

    @Test
    fun detectsPngMagicBytes() {
        val pngBytes = byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A)
        assertEquals(FileFormat.PNG, FileSignatureDetector.detectFromBytes(pngBytes, extensionHint = "jpg").format)
    }

    @Test
    fun detectsWebpAndPdf() {
        val webp = "RIFF\u0000\u0000\u0000\u0000WEBP".toByteArray(Charsets.US_ASCII)
        val pdf = "%PDF-1.7\n%".toByteArray(Charsets.US_ASCII)
        assertEquals(FileFormat.WEBP, FileSignatureDetector.detectFromBytes(webp).format)
        assertEquals(FileFormat.PDF, FileSignatureDetector.detectFromBytes(pdf).format)
    }

    @Test
    fun distinguishesOfficeFormatsFromZip() {
        val pk = byteArrayOf(0x50, 0x4B, 0x03, 0x04, 0x14, 0x00)
        assertEquals(FileFormat.ZIP, FileSignatureDetector.detectFromBytes(pk, zipEntryNames = listOf("a.txt")).format)
        assertEquals(FileFormat.DOCX, FileSignatureDetector.detectFromBytes(pk, zipEntryNames = listOf("word/document.xml")).format)
        assertEquals(FileFormat.XLSX, FileSignatureDetector.detectFromBytes(pk, zipEntryNames = listOf("xl/workbook.xml")).format)
        assertEquals(FileFormat.PPTX, FileSignatureDetector.detectFromBytes(pk, zipEntryNames = listOf("ppt/slides/slide1.xml")).format)
    }

    @Test
    fun csvAndJsonRoundTripPreservesZeroAndZipCodes() {
        val csv = "code,count,label\n01234,0,\"alpha, beta\"\n"
        val json = StructuredTextConverters.csvToJson(csv)
        assertTrue(json.contains("\"01234\""))
        assertTrue(json.contains("\"count\": 0"))
        assertTrue(json.contains("alpha, beta"))

        val backToCsv = StructuredTextConverters.jsonToCsv(json)
        assertTrue(backToCsv.contains("01234"))
        assertTrue(backToCsv.contains("\"alpha, beta\""))
    }

    @Test
    fun xmlToCsvAndPrettyPrintWork() {
        val xml = "<items><item id=\"1\"><name>Dial</name></item><item id=\"2\"><name>Lens</name></item></items>"
        val csv = StructuredTextConverters.xmlToCsv(xml)
        assertTrue(csv.contains("@id"))
        assertTrue(csv.contains("Dial"))
        assertTrue(csv.contains("Lens"))
        val pretty = StructuredTextConverters.prettyPrintXml(xml)
        assertTrue(pretty.lines().size >= 5)
    }

    @Test
    fun rtfAndHtmlEntitiesConvertCleanly() {
        val rtf = "{\\rtf1\\ansi{\\fonttbl{\\f0 Arial;}}Hello\\par World}"
        val text = StructuredTextConverters.rtfToPlainText(rtf)
        assertTrue(text.contains("Hello"))
        assertTrue(text.contains("World"))
        assertFalse(text.contains("fonttbl"))

        val html = "<h1>Title &#8212; Test</h1><p>A &amp; B &#x2605;</p>"
        val plain = StructuredTextConverters.htmlToPlainText(html)
        assertTrue(plain.contains("—"))
        assertTrue(plain.contains("A & B"))
    }

    @Test
    fun markdownToHtmlFormatsListsAndCode() {
        val md = "# Heading\n\n- one\n- two\n\n```kt\nval x = 1\n```"
        val html = StructuredTextConverters.markdownToHtml("Doc", md)
        assertTrue(html.contains("<h1>Heading</h1>"))
        assertTrue(html.contains("<ul>"))
        assertTrue(html.contains("<li>one</li>"))
        assertTrue(html.contains("<pre><code>"))
    }

    @Test
    fun radialWheelHitTestingRespectsDeadZoneAndSlices() {
        assertNull(RadialWheelGeometry.hitTestSlice(10f, 10f, 6, innerDeadZonePx = 40f))
        assertEquals(0, RadialWheelGeometry.hitTestSlice(0f, -80f, 6, innerDeadZonePx = 40f))
        assertEquals(3, RadialWheelGeometry.hitTestSlice(0f, 80f, 6, innerDeadZonePx = 40f))
        assertNotNull(RadialWheelGeometry.hitTestSlice(80f, 0f, 6, innerDeadZonePx = 40f))
        assertNull(RadialWheelGeometry.hitTestSlice(300f, 0f, 6, innerDeadZonePx = 40f, maxOuterRadiusPx = 180f))
    }

    @Test
    fun validTargetsNeverIncludeSourceAndPdfSupportsMultiPageTargets() {
        assertFalse(FileFormat.PNG.validTargets().contains(FileFormat.PNG))
        assertTrue(FileFormat.PDF.validTargets(pageCount = 3).contains(FileFormat.JPEG))
        assertTrue(FileFormat.PDF.validTargets(pageCount = 3).contains(FileFormat.ZIP))
        assertTrue(FileFormat.XML.validTargets().contains(FileFormat.CSV))
        assertTrue(FileFormat.TIFF.validTargets().none { it == FileFormat.JPEG })
    }
}
