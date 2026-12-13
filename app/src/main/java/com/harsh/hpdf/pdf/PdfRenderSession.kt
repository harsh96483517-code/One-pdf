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
import kotlin.math.roundToInt

class PdfLockedException(val wrongPassword: Boolean) : Exception("This PDF is password protected")
class PasswordRequiredException(val uri: String) : Exception("Password required")

sealed interface SessionLoad {
    data object Loading : SessionLoad
    class Ready(val session: PdfRenderSession) : SessionLoad
    class Locked(val wrongPassword: Boolean) : SessionLoad
    class Failed(val message: String) : SessionLoad
}

/** Thin, thread-safe wrapper around the native PdfRenderer (which only allows one open page at a time). */
class PdfRenderSession private constructor(
    private val pfd: ParcelFileDescriptor,
    private val renderer: PdfRenderer,
    private val temp: File?,
) : Closeable {
    val pageCount: Int = renderer.pageCount
    private val mutex = Mutex()
    @Volatile private var closed = false

    suspend fun pageAspect(index: Int): Float = withContext(Dispatchers.Default) {
        mutex.withLock {
            if (closed) 1.414f else renderer.openPage(index).use { it.height.toFloat() / it.width.toFloat() }
        }
    }

    suspend fun render(index: Int, widthPx: Int): Bitmap? = withContext(Dispatchers.Default) {
        mutex.withLock {
            if (closed) return@withLock null
            renderer.openPage(index).use { page ->
                val w = widthPx.coerceAtLeast(16)
                val h = (w * page.height.toFloat() / page.width).roundToInt().coerceAtLeast(1)
                val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                bmp.eraseColor(Color.WHITE)
                page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                bmp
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
                temp?.delete()
            }
        }
    }

    companion object {
        fun open(context: Context, uri: Uri, password: String?): PdfRenderSession {
            val resolver = context.contentResolver
            val pfd = resolver.openFileDescriptor(uri, "r") ?: throw FileNotFoundException(uri.toString())
            try {
                return build(pfd, password, null)
            } catch (e: SecurityException) {
                pfd.closeQuietly(); throw PdfLockedException(password != null)
            } catch (e: IOException) {
                // Some providers hand out non-seekable descriptors: retry from a cached copy.
                pfd.closeQuietly()
                val tmp = File.createTempFile("pdf", ".pdf", context.cacheDir)
                val input = resolver.openInputStream(uri) ?: throw e
                input.use { i -> tmp.outputStream().use { o -> i.copyTo(o) } }
                val pfd2 = ParcelFileDescriptor.open(tmp, ParcelFileDescriptor.MODE_READ_ONLY)
                try {
                    return build(pfd2, password, tmp)
                } catch (se: SecurityException) {
                    pfd2.closeQuietly(); tmp.delete(); throw PdfLockedException(password != null)
                } catch (e2: Exception) {
                    pfd2.closeQuietly(); tmp.delete(); throw e2
                }
            }
        }

        @SuppressLint("NewApi")
        private fun build(pfd: ParcelFileDescriptor, password: String?, temp: File?): PdfRenderSession {
            val r = if (Build.VERSION.SDK_INT >= 35 && password != null)
                PdfRenderer(pfd, LoadParams.Builder().setPassword(password).build())
            else PdfRenderer(pfd)
            return PdfRenderSession(pfd, r, temp)
        }

        private fun ParcelFileDescriptor.closeQuietly() { try { close() } catch (_: Exception) {} }
    }
}
