package com.example.data.io

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.pdf.PdfRenderer
import android.media.ExifInterface
import android.net.Uri
import android.os.ParcelFileDescriptor
import androidx.core.content.FileProvider
import java.io.File
import java.io.FileOutputStream

/**
 * Prepares PDF pages (via native PdfRenderer), gallery images, camera captures,
 * and huge pasted text into safe, memory-bounded batches for extraction.
 */
object PdfAndImagePagePreparer {

    private const val MAX_IMAGE_EDGE_PX = 1600

    fun countPdfPages(context: Context, uri: Uri): Result<Int> = runCatching {
        val pfd = openPdfDescriptor(context, uri)
        pfd.use {
            PdfRenderer(it).use { renderer ->
                renderer.pageCount
            }
        }
    }.recoverCatching { err ->
        val msg = when {
            err is SecurityException || err.message?.contains("password", ignoreCase = true) == true ->
                "ملف PDF محمي بكلمة مرور أو لا يمكن الوصول إليه."
            else -> "تعذر فتح ملف PDF: تأكد من أنه ملف غير تالف."
        }
        throw IllegalStateException(msg, err)
    }

    fun renderPdfPage(
        context: Context,
        uri: Uri,
        pageIndexZeroBased: Int
    ): Bitmap {
        val pfd = openPdfDescriptor(context, uri)
        return pfd.use {
            PdfRenderer(it).use { renderer ->
                if (pageIndexZeroBased !in 0 until renderer.pageCount) {
                    throw IndexOutOfBoundsException("رقم الصفحة غير صالح: ${pageIndexZeroBased + 1}")
                }
                renderer.openPage(pageIndexZeroBased).use { page ->
                    val scale = minOf(
                        MAX_IMAGE_EDGE_PX.toFloat() / maxOf(page.width, page.height).toFloat(),
                        2.0f
                    ).coerceAtLeast(0.5f)
                    val targetW = (page.width * scale).toInt().coerceAtLeast(1)
                    val targetH = (page.height * scale).toInt().coerceAtLeast(1)
                    val bmp = Bitmap.createBitmap(targetW, targetH, Bitmap.Config.ARGB_8888)
                    val canvas = Canvas(bmp)
                    canvas.drawColor(Color.WHITE)
                    page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                    bmp
                }
            }
        }
    }

    fun decodeImageBitmap(context: Context, uri: Uri): Bitmap {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, bounds)
        } ?: throw IllegalStateException("تعذر فتح الصورة المختارة")

        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
            throw IllegalStateException("ملف الصورة غير صالح")
        }

        var sample = 1
        while (maxOf(bounds.outWidth / sample, bounds.outHeight / sample) > MAX_IMAGE_EDGE_PX * 1.4f) {
            sample *= 2
        }

        val decodeOpts = BitmapFactory.Options().apply {
            inSampleSize = sample
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val decoded = context.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, decodeOpts)
        } ?: throw IllegalStateException("تعذر فك تشفير الصورة")

        val rotation = readExifRotation(context, uri)
        val rotated = if (rotation != 0f) {
            val matrix = Matrix().apply { postRotate(rotation) }
            Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, matrix, true).also {
                if (it != decoded) decoded.recycle()
            }
        } else {
            decoded
        }

        return scaleDownIfNeeded(rotated)
    }

    fun createCameraCaptureTarget(context: Context): Pair<File, Uri> {
        val dir = File(context.cacheDir, "camera_imports").apply { mkdirs() }
        val file = File(dir, "scan_${System.currentTimeMillis()}.jpg")
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        return file to uri
    }

    fun copyPdfToCache(context: Context, sourceUri: Uri): Uri {
        val dir = File(context.cacheDir, "pdf_imports").apply { mkdirs() }
        val dest = File(dir, "import_${System.currentTimeMillis()}.pdf")
        context.contentResolver.openInputStream(sourceUri)?.use { input ->
            FileOutputStream(dest).use { output -> input.copyTo(output) }
        } ?: throw IllegalStateException("تعذر نسخ ملف PDF مؤقتاً")
        return Uri.fromFile(dest)
    }

    /**
     * Splits massive unstructured pasted text cleanly on paragraph / question boundaries
     * so Gemini or chunked processing never hits output token limits.
     */
    fun chunkRawText(rawText: String, maxChars: Int = 2200): List<String> {
        val cleaned = rawText.removePrefix("\uFEFF").trim()
        if (cleaned.isEmpty()) return emptyList()
        if (cleaned.length <= maxChars) return listOf(cleaned)

        val chunks = mutableListOf<String>()
        val current = StringBuilder()
        val paragraphs = cleaned.split(Regex("\\n\\s*\\n+"))
        for (para in paragraphs) {
            val p = para.trim()
            if (p.isEmpty()) continue
            if (current.length + p.length + 2 <= maxChars) {
                if (current.isNotEmpty()) current.append("\n\n")
                current.append(p)
            } else {
                if (current.isNotEmpty()) {
                    chunks += current.toString()
                    current.clear()
                }
                if (p.length <= maxChars) {
                    current.append(p)
                } else {
                    // Split oversized single paragraph by line
                    val lines = p.lines()
                    for (line in lines) {
                        val l = line.trim()
                        if (l.isEmpty()) continue
                        if (current.length + l.length + 1 > maxChars && current.isNotEmpty()) {
                            chunks += current.toString()
                            current.clear()
                        }
                        if (l.length > maxChars) {
                            l.chunked(maxChars).forEach { slice -> chunks += slice }
                        } else {
                            if (current.isNotEmpty()) current.append('\n')
                            current.append(l)
                        }
                    }
                }
            }
        }
        if (current.isNotEmpty()) chunks += current.toString()
        return chunks
    }

    private fun openPdfDescriptor(context: Context, uri: Uri): ParcelFileDescriptor =
        context.contentResolver.openFileDescriptor(uri, "r")
            ?: throw IllegalStateException("تعذر فتح ملف PDF")

    private fun readExifRotation(context: Context, uri: Uri): Float = runCatching {
        context.contentResolver.openInputStream(uri)?.use { stream ->
            val exif = ExifInterface(stream)
            when (exif.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
                ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                else -> 0f
            }
        } ?: 0f
    }.getOrDefault(0f)

    private fun scaleDownIfNeeded(bmp: Bitmap): Bitmap {
        val maxDim = maxOf(bmp.width, bmp.height)
        if (maxDim <= MAX_IMAGE_EDGE_PX) return bmp
        val ratio = MAX_IMAGE_EDGE_PX.toFloat() / maxDim.toFloat()
        val w = (bmp.width * ratio).toInt().coerceAtLeast(1)
        val h = (bmp.height * ratio).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(bmp, w, h, true).also {
            if (it != bmp) bmp.recycle()
        }
    }
}
