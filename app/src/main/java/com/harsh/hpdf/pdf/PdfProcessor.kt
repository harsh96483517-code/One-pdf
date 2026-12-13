package com.harsh.hpdf.pdf

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.pdf.PdfDocument
import android.net.Uri
import androidx.exifinterface.media.ExifInterface
import com.harsh.hpdf.data.PdfFileManager
import com.tom_roush.pdfbox.io.MemoryUsageSetting
import com.tom_roush.pdfbox.multipdf.PDFMergerUtility
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.encryption.AccessPermission
import com.tom_roush.pdfbox.pdmodel.encryption.InvalidPasswordException
import com.tom_roush.pdfbox.pdmodel.encryption.StandardProtectionPolicy
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.max
import kotlin.math.roundToInt

/** Real PDF processing. Every operation writes a NEW file to Downloads/H PDF; originals are never modified. */
class PdfProcessor(private val context: Context, private val files: PdfFileManager) {
    /** Passwords typed by the user for locked PDFs (kept in memory only). */
    val passwords = ConcurrentHashMap<String, String>()

    private fun stamp() = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
    private fun baseName(name: String) = name.removeSuffix(".pdf").removeSuffix(".PDF")

    private fun openDoc(uri: Uri): PDDocument {
        val stream = context.contentResolver.openInputStream(uri) ?: throw IOException("Cannot open the PDF")
        stream.use {
            try {
                val doc = PDDocument.load(it, passwords[uri.toString()] ?: "")
                doc.setAllSecurityToBeRemoved(true)
                return doc
            } catch (e: InvalidPasswordException) {
                passwords.remove(uri.toString())
                throw PasswordRequiredException(uri.toString())
            }
        }
    }

    private fun save(name: String, block: (java.io.OutputStream) -> Unit): Uri {
        val out = files.createPdfOutput(name)
        files.writeTo(out, block)
        return out
    }

    suspend fun extractPages(src: Uri, srcName: String, pages: List<Int>): Uri = withContext(Dispatchers.IO) {
        if (pages.isEmpty()) throw IOException("No pages selected")
        openDoc(src).use { doc ->
            PDDocument().use { out ->
                pages.sorted().forEach { out.importPage(doc.getPage(it)) }
                save("${baseName(srcName)}_extracted.pdf") { out.save(it) }
            }
        }
    }

    suspend fun deletePages(src: Uri, srcName: String, pages: List<Int>): Uri = withContext(Dispatchers.IO) {
        openDoc(src).use { doc ->
            if (pages.size >= doc.numberOfPages) throw IOException("You can't delete every page")
            pages.sortedDescending().forEach { doc.removePage(it) }
            save("${baseName(srcName)}_edited.pdf") { doc.save(it) }
        }
    }

    suspend fun reverse(src: Uri, srcName: String): Uri = withContext(Dispatchers.IO) {
        openDoc(src).use { doc ->
            PDDocument().use { out ->
                for (i in doc.numberOfPages - 1 downTo 0) out.importPage(doc.getPage(i))
                save("${baseName(srcName)}_reversed.pdf") { out.save(it) }
            }
        }
    }

    suspend fun protect(src: Uri, srcName: String, password: String): Uri = withContext(Dispatchers.IO) {
        openDoc(src).use { doc ->
            val policy = StandardProtectionPolicy(password, password, AccessPermission())
            policy.setEncryptionKeyLength(128)
            doc.protect(policy)
            save("${baseName(srcName)}_protected.pdf") { doc.save(it) }
        }
    }

    suspend fun merge(sources: List<Uri>): Uri = withContext(Dispatchers.IO) {
        if (sources.size < 2) throw IOException("Select at least two PDFs")
        val streams = sources.map { context.contentResolver.openInputStream(it) ?: throw IOException("Cannot open a PDF") }
        try {
            save("Merged_${stamp()}.pdf") { out ->
                try {
                    val m = PDFMergerUtility()
                    m.setDestinationStream(out)
                    streams.forEach { m.addSource(it) }
                    m.mergeDocuments(MemoryUsageSetting.setupMainMemoryOnly())
                } catch (e: InvalidPasswordException) {
                    throw IOException("One of the PDFs is password protected. Protected files can't be merged.")
                }
            }
        } finally {
            streams.forEach { runCatching { it.close() } }
        }
    }

    suspend fun exportPages(
        src: Uri, srcName: String, pages: List<Int>, png: Boolean, onProgress: (Float) -> Unit,
    ): Int = withContext(Dispatchers.IO) {
        val base = baseName(srcName)
        val fmt = if (png) Bitmap.CompressFormat.PNG else Bitmap.CompressFormat.JPEG
        val ext = if (png) "png" else "jpg"
        val mime = if (png) "image/png" else "image/jpeg"
        val session = try { PdfRenderSession.open(context, src, passwords[src.toString()]) }
        catch (e: PdfLockedException) { throw PasswordRequiredException(src.toString()) }
        session.use { s ->
            pages.sorted().forEachIndexed { n, idx ->
                val bmp = s.render(idx, 1800) ?: throw IOException("Rendering was cancelled")
                val out = files.createImageOutput("${base}_page_${idx + 1}.$ext", mime)
                files.writeTo(out) { bmp.compress(fmt, if (png) 100 else 92, it) }
                bmp.recycle()
                onProgress((n + 1f) / pages.size)
            }
        }
        pages.size
    }

    suspend fun imagesToPdf(images: List<Uri>, onProgress: (Float) -> Unit): Uri = withContext(Dispatchers.IO) {
        val pdf = PdfDocument()
        try {
            images.forEachIndexed { index, uri ->
                val bmp = decode(uri, 2600) ?: throw IOException("Could not read image ${index + 1}")
                val pageW = 595
                val pageH = max(1, (pageW * bmp.height.toFloat() / bmp.width).roundToInt())
                val page = pdf.startPage(PdfDocument.PageInfo.Builder(pageW, pageH, index + 1).create())
                page.canvas.drawColor(Color.WHITE)
                page.canvas.drawBitmap(bmp, null, RectF(0f, 0f, pageW.toFloat(), pageH.toFloat()), Paint(Paint.FILTER_BITMAP_FLAG))
                pdf.finishPage(page)
                bmp.recycle()
                onProgress((index + 1f) / images.size)
            }
            save("Images_${stamp()}.pdf") { pdf.writeTo(it) }
        } finally {
            pdf.close()
        }
    }

    private fun decode(uri: Uri, maxEdge: Int): Bitmap? {
        val resolver = context.contentResolver
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        if (bounds.outWidth <= 0) return null
        var sample = 1
        while (max(bounds.outWidth, bounds.outHeight) / (sample * 2) >= maxEdge) sample *= 2
        val opts = BitmapFactory.Options().apply { inSampleSize = sample }
        val raw = resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) } ?: return null
        val exif: Int? = try {
            resolver.openInputStream(uri)?.use { ExifInterface(it).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL) }
        } catch (e: Exception) { null }
        val orientation = exif ?: ExifInterface.ORIENTATION_NORMAL
        val m = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> m.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> m.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> m.postRotate(270f)
            else -> return raw
        }
        val rotated = Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height, m, true)
        if (rotated !== raw) raw.recycle()
        return rotated
    }
}
