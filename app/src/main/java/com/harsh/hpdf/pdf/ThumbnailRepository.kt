package com.harsh.hpdf.pdf

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.LruCache
import com.harsh.hpdf.data.PdfDoc
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest

/** Real first-page previews. Cache key includes size + modified date, so edited files get new thumbnails. */
class ThumbnailRepository(private val context: Context) {
    private val memory = object : LruCache<String, Bitmap>((Runtime.getRuntime().maxMemory() / 1024 / 8).toInt()) {
        override fun sizeOf(key: String, value: Bitmap) = value.byteCount / 1024
    }
    private val dir = File(context.cacheDir, "thumbs").apply { mkdirs() }
    private val gate = Semaphore(3)

    init {
        runCatching {
            val files = dir.listFiles()?.sortedBy { it.lastModified() } ?: emptyList()
            var total = files.sumOf { it.length() }
            for (f in files) { if (total <= 60L * 1024 * 1024) break; total -= f.length(); f.delete() }
        }
    }

    private fun sha1(s: String) = MessageDigest.getInstance("SHA-1").digest(s.toByteArray()).joinToString("") { "%02x".format(it) }

    suspend fun load(doc: PdfDoc, widthPx: Int = 420, password: String? = null): Bitmap? {
        val key = "${doc.uri}|${doc.modified}|${doc.size}|$widthPx"
        memory.get(key)?.let { return it }
        return gate.withPermit {
            withContext(Dispatchers.IO) {
                val f = File(dir, sha1(key) + ".jpg")
                if (f.exists()) {
                    val cached = BitmapFactory.decodeFile(f.path)
                    if (cached != null) { memory.put(key, cached); return@withContext cached }
                }
                try {
                    PdfRenderSession.open(context, Uri.parse(doc.uri), password).use { s ->
                        if (s.pageCount == 0) null else {
                            val b = s.render(0, widthPx)
                            if (b != null) {
                                runCatching { FileOutputStream(f).use { b.compress(Bitmap.CompressFormat.JPEG, 88, it) } }
                                memory.put(key, b)
                            }
                            b
                        }
                    }
                } catch (e: Exception) { null }
            }
        }
    }
}
