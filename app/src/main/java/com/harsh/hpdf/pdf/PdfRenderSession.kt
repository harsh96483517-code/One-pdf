package com.harsh.hpdf.pdf

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.pdf.LoadParams
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.Build
import android.os.ParcelFileDescriptor
import android.util.LruCache
import com.tom_roush.pdfbox.io.MemoryUsageSetting
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.encryption.InvalidPasswordException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.Closeable
import java.io.File
import java.io.FileNotFoundException
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.roundToInt
import kotlin.math.sqrt

class PdfLockedException(val wrongPassword: Boolean) : Exception("This PDF is password protected")
class PasswordRequiredException(val uri: String) : Exception("Password required")

sealed interface SessionLoad {
    data object Loading : SessionLoad
    class Ready(val session: PdfRenderSession) : SessionLoad
    class Locked(val wrongPassword: Boolean) : SessionLoad
    class Failed(val message: String) : SessionLoad
}

/**
 * Thread-safe wrapper around the native PdfRenderer (which only allows one open page at a time).
 * Adds a size-bounded bitmap cache, per-page size cache and an out-of-memory guard.
 */
class PdfRenderSession private constructor(
    private val pfd: ParcelFileDescriptor,
    private val renderer: PdfRenderer,
    private val temp: File?,
) : Closeable {
    val pageCount: Int = renderer.pageCount
    private val mutex = Mutex()
    @Volatile private var closed = false
    private val aspects = ConcurrentHashMap<Int, Float>()
    private val sizes = ConcurrentHashMap<Int, Pair<Float, Float>>()

    private val cache = object : LruCache<String, Bitmap>(
        (minOf(Runtime.getRuntime().maxMemory() / 6, 120L * 1024 * 1024) / 1024).toInt().coerceAtLeast(8 * 1024)
    ) {
        override fun sizeOf(key: String, value: Bitmap) = (value.byteCount / 1024).coerceAtLeast(1)
    }

    fun cachedAspect(index: Int): Float? = aspects[index]
    fun cachedBitmap(index: Int, widthPx: Int): Bitmap? = cache.get(key(index, widthPx))?.takeIf { !it.isRecycled }
    private fun key(index: Int, w: Int) = "$index@$w"

    /** Page width/height in PDF points (1/72 inch). */
    suspend fun pageSize(index: Int): Pair<Float, Float> {
        sizes[index]?.let { return it }
        return withContext(Dispatchers.Default) {
            mutex.withLock {
                if (closed) return@withLock 595f to 842f
                renderer.openPage(index).use { p ->
                    val r = p.width.toFloat().coerceAtLeast(1f) to p.height.toFloat().coerceAtLeast(1f)
                    sizes[index] = r
                    aspects[index] = r.second / r.first
                    r
                }
            }
        }
    }

    suspend fun pageAspect(index: Int): Float {
        aspects[index]?.let { return it }
        val s = pageSize(index)
        return s.second / s.first
    }

    /** Renders [index] at [widthPx]. Returns null if the session was closed or memory ran out. */
    suspend fun render(index: Int, widthPx: Int): Bitmap? {
        val w0 = widthPx.coerceIn(16, 4096)
        cachedBitmap(index, w0)?.let { return it }
        return withContext(Dispatchers.Default) {
            mutex.withLock {
                if (closed) return@withLock null
                cachedBitmap(index, w0)?.let { return@withLock it }
                try {
                    renderer.openPage(index).use { page ->
                        val aspect = page.height.toFloat() / page.width.toFloat().coerceAtLeast(1f)
                        sizes[index] = page.width.toFloat() to page.height.toFloat()
                        aspects[index] = aspect
                        var w = w0
                        var h = (w * aspect).roundToInt().coerceAtLeast(1)
                        // Hard cap on pixels per page (~48 MB) so huge zoom levels or odd page sizes never OOM.
                        val maxPixels = 12_000_000L
                        if (w.toLong() * h > maxPixels) {
                            val f = sqrt(maxPixels.toDouble() / (w.toDouble() * h)).toFloat()
                            w = (w * f).roundToInt().coerceAtLeast(16)
                            h = (h * f).roundToInt().coerceAtLeast(1)
                        }
                        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                        bmp.eraseColor(Color.WHITE)
                        page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        cache.put(key(index, w0), bmp)
                        bmp
                    }
                } catch (oom: OutOfMemoryError) {
                    cache.evictAll()
                    null
                }
            }
        }
    }

    override fun close() {
        if (closed) return
        closed = true
        CoroutineScope(Dispatchers.IO).launch {
            mutex.withLock {
                try { renderer.close() } catch (_: Exception) {}
                try { pfd.close() } catch (_: Exception) {}
                cache.evictAll()
                temp?.delete()
            }
        }
    }

    companion object {
        /**
         * Opens [uri]. Throws [PdfLockedException] (needs/has wrong password), [SecurityException] (file access lost),
         * or [IOException] with a user-readable message.
         */
        fun open(context: Context, uri: Uri, password: String?): PdfRenderSession {
            val resolver = context.contentResolver

            // Android < 15 cannot open protected files natively: decrypt a private temp copy with PDFBox instead.
            if (password != null && Build.VERSION.SDK_INT < 35) {
                val tmp = decryptToTemp(context, uri, password)
                return openTemp(tmp, null)
            }

            val pfd = try {
                resolver.openFileDescriptor(uri, "r")
            } catch (e: FileNotFoundException) {
                throw IOException("The file could not be found. It may have been moved or deleted.", e)
            } catch (e: SecurityException) {
                throw SecurityException("Access to this file was lost. Add it to the library again.")
            } ?: throw IOException("This location did not provide the file.")

            // statSize < 0 means a pipe / non-seekable provider: PdfRenderer needs random access, so copy first.
            if (pfd.statSize < 0) {
                pfd.closeQuietly()
                return openCopy(context, uri, password)
            }
            if (pfd.statSize == 0L) {
                pfd.closeQuietly()
                throw IOException("This file is empty (0 bytes).")
            }
            try {
                return build(pfd, password, null)
            } catch (e: PdfLockedException) {
                pfd.closeQuietly(); throw e
            } catch (e: IOException) {
                pfd.closeQuietly()
                return openCopy(context, uri, password)
            } catch (e: Exception) {
                pfd.closeQuietly()
                throw IOException("This file could not be read as a PDF. It may be damaged.", e)
            }
        }

        private fun openCopy(context: Context, uri: Uri, password: String?): PdfRenderSession {
            val tmp = File.createTempFile("pdf", ".pdf", context.cacheDir)
            try {
                val input = context.contentResolver.openInputStream(uri) ?: throw IOException("Cannot read this file.")
                input.use { i -> tmp.outputStream().use { o -> i.copyTo(o) } }
                if (tmp.length() == 0L) throw IOException("This file is empty (0 bytes).")
                return openTemp(tmp, password)
            } catch (e: Throwable) {
                tmp.delete()
                throw e
            }
        }

        private fun openTemp(tmp: File, password: String?): PdfRenderSession {
            val pfd = ParcelFileDescriptor.open(tmp, ParcelFileDescriptor.MODE_READ_ONLY)
            try {
                return build(pfd, password, tmp)
            } catch (e: PdfLockedException) {
                pfd.closeQuietly(); tmp.delete(); throw e
            } catch (e: Exception) {
                pfd.closeQuietly(); tmp.delete()
                throw IOException("This file could not be read as a PDF. It may be damaged.", e)
            }
        }

        @SuppressLint("NewApi")
        private fun build(pfd: ParcelFileDescriptor, password: String?, temp: File?): PdfRenderSession {
            val r = try {
                if (Build.VERSION.SDK_INT >= 35 && password != null)
                    PdfRenderer(pfd, LoadParams.Builder().setPassword(password).build())
                else PdfRenderer(pfd)
            } catch (e: SecurityException) {
                throw PdfLockedException(password != null)
            }
            if (r.pageCount <= 0) {
                runCatching { r.close() }
                throw IOException("This PDF has no pages.")
            }
            return PdfRenderSession(pfd, r, temp)
        }

        private fun decryptToTemp(context: Context, uri: Uri, password: String): File {
            val tmp = File.createTempFile("pdfdec", ".pdf", context.cacheDir)
            try {
                val stream = context.contentResolver.openInputStream(uri) ?: throw FileNotFoundException(uri.toString())
                stream.use { s ->
                    PDDocument.load(s, password, MemoryUsageSetting.setupMainMemoryOnly()).use { doc ->
                        doc.setAllSecurityToBeRemoved(true)
                        doc.save(tmp)
                    }
                }
                return tmp
            } catch (e: InvalidPasswordException) {
                tmp.delete(); throw PdfLockedException(true)
            } catch (e: Throwable) {
                tmp.delete(); throw e
            }
        }

        private fun ParcelFileDescriptor.closeQuietly() { try { close() } catch (_: Exception) {} }
    }
}
