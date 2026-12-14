package com.harsh.hpdf.pdf

import android.content.Context
import android.net.Uri
import android.util.LruCache
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.interactive.documentnavigation.outline.PDOutlineItem
import com.tom_roush.pdfbox.text.PDFTextStripper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.Closeable
import java.io.File
import java.io.IOException

data class TocItem(val title: String, val page: Int, val level: Int)
data class TextHit(val page: Int, val snippet: String)

/**
 * Text layer access (search inside PDF, table of contents, copy page text) through PDFBox.
 * The document is opened lazily from a private on-disk copy, so large files are not loaded into the heap.
 * Scanned PDFs have no text layer and will simply return no hits.
 */
class PdfTextIndex(
    private val context: Context,
    private val uri: Uri,
    private val password: String?,
) : Closeable {
    private val mutex = Mutex()
    private var tmp: File? = null
    private var doc: PDDocument? = null
    private val texts = LruCache<Int, String>(150)
    @Volatile private var closed = false

    private fun document(): PDDocument {
        doc?.let { return it }
        val f = File.createTempFile("txt", ".pdf", context.cacheDir)
        tmp = f
        val input = context.contentResolver.openInputStream(uri) ?: throw IOException("Cannot read this file.")
        input.use { i -> f.outputStream().use { o -> i.copyTo(o) } }
        val d = PDDocument.load(f, password ?: "")
        d.setAllSecurityToBeRemoved(true)
        doc = d
        return d
    }

    suspend fun pageCount(): Int = withContext(Dispatchers.IO) { mutex.withLock { document().numberOfPages } }

    suspend fun pageText(index: Int): String = withContext(Dispatchers.IO) {
        mutex.withLock {
            texts.get(index)?.let { return@withLock it }
            if (closed) return@withLock ""
            val d = document()
            val s = PDFTextStripper()
            s.setStartPage(index + 1)
            s.setEndPage(index + 1)
            val t = s.getText(d).replace(Regex("\\s+"), " ").trim()
            texts.put(index, t)
            t
        }
    }

    suspend fun toc(): List<TocItem> = withContext(Dispatchers.IO) {
        mutex.withLock {
            if (closed) return@withLock emptyList()
            val d = document()
            val outline = d.documentCatalog.documentOutline ?: return@withLock emptyList()
            val out = ArrayList<TocItem>()
            fun walk(first: PDOutlineItem?, level: Int) {
                var cur = first
                while (cur != null && out.size < 2000) {
                    val page = try {
                        val p = cur.findDestinationPage(d)
                        if (p != null) d.pages.indexOf(p) else -1
                    } catch (e: Exception) { -1 }
                    val title = cur.getTitle()?.trim().orEmpty()
                    if (title.isNotEmpty() && page >= 0) out += TocItem(title, page, level)
                    walk(cur.getFirstChild(), level + 1)
                    cur = cur.getNextSibling()
                }
            }
            walk(outline.getFirstChild(), 0)
            out
        }
    }

    /** Scans page by page (cancellable). Returns up to 300 hits, at most 3 per page. */
    suspend fun search(query: String, onProgress: (done: Int, total: Int) -> Unit): List<TextHit> {
        val q = query.trim()
        if (q.isEmpty()) return emptyList()
        val total = pageCount()
        val hits = ArrayList<TextHit>()
        for (i in 0 until total) {
            currentCoroutineContext().ensureActive()
            val text = pageText(i)
            var from = 0
            var perPage = 0
            while (perPage < 3 && hits.size < 300) {
                val idx = text.indexOf(q, from, ignoreCase = true)
                if (idx < 0) break
                val a = (idx - 36).coerceAtLeast(0)
                val b = (idx + q.length + 60).coerceAtMost(text.length)
                hits += TextHit(i, (if (a > 0) "…" else "") + text.substring(a, b) + (if (b < text.length) "…" else ""))
                perPage++
                from = idx + q.length
            }
            if (i % 5 == 0 || i == total - 1) onProgress(i + 1, total)
            if (hits.size >= 300) break
        }
        return hits
    }

    override fun close() {
        closed = true
        val d = doc
        val f = tmp
        doc = null
        tmp = null
        Thread {
            try { d?.close() } catch (_: Exception) {}
            f?.delete()
        }.start()
    }
}
