package com.example.core.convert

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.pdf.PdfDocument
import android.graphics.pdf.PdfRenderer
import android.media.ExifInterface
import android.os.Build
import android.os.ParcelFileDescriptor
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.OutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.min
import kotlin.math.roundToInt

object ImageEncoders {

    private const val MAX_DECODE_DIMENSION = 2560

    fun decodeBitmapSafely(file: File): Bitmap {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            runCatching {
                val source = ImageDecoder.createSource(file)
                return ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                    decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                    val w = info.size.width
                    val h = info.size.height
                    val maxSide = maxOf(w, h)
                    if (maxSide > MAX_DECODE_DIMENSION) {
                        val scale = MAX_DECODE_DIMENSION.toFloat() / maxSide
                        decoder.setTargetSize(
                            (w * scale).roundToInt().coerceAtLeast(1),
                            (h * scale).roundToInt().coerceAtLeast(1)
                        )
                    }
                }
            }
        }
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, bounds)
        var sample = 1
        while (bounds.outWidth / sample > MAX_DECODE_DIMENSION ||
            bounds.outHeight / sample > MAX_DECODE_DIMENSION
        ) {
            sample *= 2
        }
        val opts = BitmapFactory.Options().apply {
            inSampleSize = sample
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val raw = BitmapFactory.decodeFile(file.absolutePath, opts)
            ?: error("This device could not decode the image stream")
        return applyExifOrientation(file, raw)
    }

    private fun applyExifOrientation(file: File, bitmap: Bitmap): Bitmap {
        val orientation = runCatching {
            ExifInterface(file.absolutePath).getAttributeInt(
                ExifInterface.TAG_ORIENTATION,
                ExifInterface.ORIENTATION_NORMAL
            )
        }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)

        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.postScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.postScale(1f, -1f)
            else -> return bitmap
        }
        return runCatching {
            val rotated = Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
            if (rotated !== bitmap) bitmap.recycle()
            rotated
        }.getOrDefault(bitmap)
    }

    fun writeJpeg(bitmap: Bitmap, out: OutputStream, quality: Int) {
        val flattened = if (bitmap.hasAlpha()) {
            val copy = Bitmap.createBitmap(bitmap.width, bitmap.height, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(copy)
            canvas.drawColor(Color.WHITE)
            canvas.drawBitmap(bitmap, 0f, 0f, null)
            copy
        } else {
            bitmap
        }
        try {
            flattened.compress(Bitmap.CompressFormat.JPEG, quality.coerceIn(20, 100), out)
        } finally {
            if (flattened !== bitmap) flattened.recycle()
        }
    }

    fun writePng(bitmap: Bitmap, out: OutputStream) {
        bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
    }

    @Suppress("DEPRECATION")
    fun writeWebp(bitmap: Bitmap, out: OutputStream, quality: Int) {
        val format = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            if (quality >= 98) Bitmap.CompressFormat.WEBP_LOSSLESS
            else Bitmap.CompressFormat.WEBP_LOSSY
        } else {
            Bitmap.CompressFormat.WEBP
        }
        bitmap.compress(format, quality.coerceIn(20, 100), out)
    }

    fun writeBmp(bitmap: Bitmap, out: OutputStream) {
        val width = bitmap.width
        val height = bitmap.height
        val rowStride = ((width * 3 + 3) / 4) * 4
        val pixelArraySize = rowStride * height
        val fileSize = 54 + pixelArraySize

        val header = ByteBuffer.allocate(54).order(ByteOrder.LITTLE_ENDIAN).apply {
            put('B'.code.toByte())
            put('M'.code.toByte())
            putInt(fileSize)
            putShort(0)
            putShort(0)
            putInt(54)
            putInt(40)
            putInt(width)
            putInt(height)
            putShort(1)
            putShort(24)
            putInt(0)
            putInt(pixelArraySize)
            putInt(2835)
            putInt(2835)
            putInt(0)
            putInt(0)
        }
        out.write(header.array())

        val pixels = IntArray(width)
        val rowBuffer = ByteArray(rowStride)
        for (y in height - 1 downTo 0) {
            bitmap.getPixels(pixels, 0, width, 0, y, width, 1)
            var idx = 0
            for (x in 0 until width) {
                val c = pixels[x]
                val a = Color.alpha(c)
                val r = if (a < 255) (Color.red(c) * a + 255 * (255 - a)) / 255 else Color.red(c)
                val g = if (a < 255) (Color.green(c) * a + 255 * (255 - a)) / 255 else Color.green(c)
                val b = if (a < 255) (Color.blue(c) * a + 255 * (255 - a)) / 255 else Color.blue(c)
                rowBuffer[idx++] = b.toByte()
                rowBuffer[idx++] = g.toByte()
                rowBuffer[idx++] = r.toByte()
            }
            while (idx < rowStride) rowBuffer[idx++] = 0
            out.write(rowBuffer)
        }
    }

    fun writeIco(bitmap: Bitmap, out: OutputStream) {
        val iconSize = 256
        val canvasBitmap = Bitmap.createBitmap(iconSize, iconSize, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(canvasBitmap)
        val scale = min(iconSize.toFloat() / bitmap.width, iconSize.toFloat() / bitmap.height)
        val drawW = (bitmap.width * scale).roundToInt()
        val drawH = (bitmap.height * scale).roundToInt()
        val left = (iconSize - drawW) / 2
        val top = (iconSize - drawH) / 2
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        canvas.drawBitmap(bitmap, null, Rect(left, top, left + drawW, top + drawH), paint)

        val pngBytes = ByteArrayOutputStream().use { baos ->
            canvasBitmap.compress(Bitmap.CompressFormat.PNG, 100, baos)
            baos.toByteArray()
        }
        canvasBitmap.recycle()

        val dir = ByteBuffer.allocate(22).order(ByteOrder.LITTLE_ENDIAN).apply {
            putShort(0)
            putShort(1)
            putShort(1)
            put(0)
            put(0)
            put(0)
            put(0)
            putShort(1)
            putShort(32)
            putInt(pngBytes.size)
            putInt(22)
        }
        out.write(dir.array())
        out.write(pngBytes)
    }

    fun writeBitmapAsPdf(bitmap: Bitmap, out: OutputStream) {
        val doc = PdfDocument()
        try {
            val isLandscape = bitmap.width >= bitmap.height
            val pageW = if (isLandscape) 842 else 595
            val pageH = if (isLandscape) 595 else 842
            val margin = 24f
            val pageInfo = PdfDocument.PageInfo.Builder(pageW, pageH, 1).create()
            val page = doc.startPage(pageInfo)
            val canvas = page.canvas
            canvas.drawColor(Color.WHITE)

            val availW = pageW - margin * 2
            val availH = pageH - margin * 2
            val scale = min(availW / bitmap.width, availH / bitmap.height)
            val drawW = bitmap.width * scale
            val drawH = bitmap.height * scale
            val left = (pageW - drawW) / 2f
            val top = (pageH - drawH) / 2f
            val dst = Rect(
                left.roundToInt(),
                top.roundToInt(),
                (left + drawW).roundToInt(),
                (top + drawH).roundToInt()
            )
            canvas.drawBitmap(bitmap, null, dst, Paint(Paint.FILTER_BITMAP_FLAG))
            doc.finishPage(page)
            doc.writeTo(out)
        } finally {
            doc.close()
        }
    }

    /**
     * Renders EVERY page of a PDF sequentially so memory stays bounded even on long documents.
     */
    fun renderAllPdfPages(
        file: File,
        maxEdge: Int = 1800,
        onPage: (pageIndex: Int, totalPages: Int, bitmap: Bitmap) -> Unit
    ): Int {
        ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
            PdfRenderer(pfd).use { renderer ->
                val count = renderer.pageCount
                require(count > 0) { "PDF contains no readable pages" }
                for (index in 0 until count) {
                    renderer.openPage(index).use { page ->
                        val maxDim = maxOf(page.width, page.height).coerceAtLeast(1)
                        val scale = (maxEdge.toFloat() / maxDim).coerceIn(1.0f, 3.0f)
                        val w = (page.width * scale).roundToInt().coerceAtLeast(1)
                        val h = (page.height * scale).roundToInt().coerceAtLeast(1)
                        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                        Canvas(bmp).drawColor(Color.WHITE)
                        page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        try {
                            onPage(index, count, bmp)
                        } finally {
                            bmp.recycle()
                        }
                    }
                }
                return count
            }
        }
    }

    fun renderPdfPageToBitmap(file: File, pageIndex: Int = 0, maxEdge: Int = 1800): Pair<Bitmap, Int> {
        ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
            PdfRenderer(pfd).use { renderer ->
                val count = renderer.pageCount
                require(count > 0) { "PDF contains no readable pages" }
                val safeIndex = pageIndex.coerceIn(0, count - 1)
                renderer.openPage(safeIndex).use { page ->
                    val maxDim = maxOf(page.width, page.height).coerceAtLeast(1)
                    val scale = (maxEdge.toFloat() / maxDim).coerceIn(1.0f, 3.0f)
                    val w = (page.width * scale).roundToInt().coerceAtLeast(1)
                    val h = (page.height * scale).roundToInt().coerceAtLeast(1)
                    val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                    Canvas(bmp).drawColor(Color.WHITE)
                    page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                    return bmp to count
                }
            }
        }
    }
}
