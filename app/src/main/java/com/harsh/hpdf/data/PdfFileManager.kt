package com.harsh.hpdf.data

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Environment
import android.provider.DocumentsContract
import android.provider.MediaStore
import android.provider.OpenableColumns
import java.io.IOException
import java.io.OutputStream
import java.text.DateFormat
import java.util.Date

fun formatSize(bytes: Long): String = when {
    bytes <= 0 -> "Unknown"
    bytes < 1024 -> "$bytes B"
    bytes < 1024 * 1024 -> "%.1f KB".format(bytes / 1024.0)
    bytes < 1024L * 1024 * 1024 -> "%.1f MB".format(bytes / (1024.0 * 1024))
    else -> "%.2f GB".format(bytes / (1024.0 * 1024 * 1024))
}

fun formatDate(ms: Long): String =
    if (ms <= 0) "Unknown" else DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(ms))

/** All Storage Access Framework / MediaStore access lives here. */
class PdfFileManager(private val context: Context) {
    private val resolver get() = context.contentResolver

    // ---- permissions -------------------------------------------------------------------------
    fun persist(uri: Uri) {
        try {
            resolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
        } catch (e: Exception) {
            try { resolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) } catch (_: Exception) {}
        }
    }

    fun release(uri: Uri) {
        try {
            resolver.releasePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
        } catch (_: Exception) {}
    }

    // ---- metadata ----------------------------------------------------------------------------
    fun readMeta(uri: Uri, folderUri: String? = null): PdfDoc? {
        try {
            resolver.query(uri, null, null, null, null)?.use { c ->
                if (!c.moveToFirst()) return null
                fun str(col: String): String? {
                    val i = c.getColumnIndex(col)
                    return if (i >= 0 && !c.isNull(i)) c.getString(i) else null
                }
                fun lng(col: String): Long? {
                    val i = c.getColumnIndex(col)
                    return if (i >= 0 && !c.isNull(i)) c.getLong(i) else null
                }
                val name = str(OpenableColumns.DISPLAY_NAME) ?: uri.lastPathSegment ?: "document.pdf"
                val size = lng(OpenableColumns.SIZE) ?: 0L
                val modified = lng(DocumentsContract.Document.COLUMN_LAST_MODIFIED)
                    ?: lng("date_modified")?.times(1000) ?: 0L
                return PdfDoc(uri.toString(), name, size, modified, folderUri = folderUri, added = System.currentTimeMillis())
            }
        } catch (_: Exception) {}
        return null
    }

    fun describe(doc: PdfDoc): List<Pair<String, String>> = listOf(
        "Name" to doc.name,
        "Size" to formatSize(doc.size),
        "Modified" to formatDate(doc.modified),
        "Pages" to if (doc.pageCount > 0) doc.pageCount.toString() else "Open the file to count",
        "Location" to (Uri.parse(doc.uri).authority ?: "Unknown"),
        "Bookmarked" to if (doc.bookmarked) "Yes" else "No",
        "Last opened" to if (doc.lastOpened > 0) formatDate(doc.lastOpened) else "Never",
    )

    // ---- folders -----------------------------------------------------------------------------
    fun folderName(tree: Uri): String {
        try {
            val doc = DocumentsContract.buildDocumentUriUsingTree(tree, DocumentsContract.getTreeDocumentId(tree))
            resolver.query(doc, arrayOf(DocumentsContract.Document.COLUMN_DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst()) return c.getString(0) ?: "Folder"
            }
        } catch (_: Exception) {}
        return "Folder"
    }

    fun scanFolder(tree: Uri): List<PdfDoc> {
        val out = ArrayList<PdfDoc>()
        val now = System.currentTimeMillis()
        fun walk(parentId: String, depth: Int) {
            val children = DocumentsContract.buildChildDocumentsUriUsingTree(tree, parentId)
            val projection = arrayOf(
                DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                DocumentsContract.Document.COLUMN_MIME_TYPE,
                DocumentsContract.Document.COLUMN_SIZE,
                DocumentsContract.Document.COLUMN_LAST_MODIFIED,
            )
            resolver.query(children, projection, null, null, null)?.use { c ->
                while (c.moveToNext()) {
                    val id = c.getString(0)
                    val name = c.getString(1) ?: continue
                    val mime = c.getString(2)
                    if (mime == DocumentsContract.Document.MIME_TYPE_DIR) {
                        if (depth < 6) walk(id, depth + 1)
                    } else if (mime == "application/pdf" || name.endsWith(".pdf", ignoreCase = true)) {
                        out += PdfDoc(
                            uri = DocumentsContract.buildDocumentUriUsingTree(tree, id).toString(),
                            name = name, size = c.getLong(3), modified = c.getLong(4),
                            folderUri = tree.toString(), added = now,
                        )
                    }
                }
            }
        }
        walk(DocumentsContract.getTreeDocumentId(tree), 0)
        return out
    }

    // ---- rename / delete / share -------------------------------------------------------------
    fun rename(doc: PdfDoc, newName: String): Uri {
        val uri = Uri.parse(doc.uri)
        val name = if (newName.endsWith(".pdf", ignoreCase = true)) newName else "$newName.pdf"
        if (uri.authority == MediaStore.AUTHORITY) {
            val v = ContentValues().apply { put(MediaStore.MediaColumns.DISPLAY_NAME, name) }
            if (resolver.update(uri, v, null, null) <= 0) throw IOException("Could not rename this file")
            return uri
        }
        return DocumentsContract.renameDocument(resolver, uri, name)
            ?: throw IOException("This location does not allow renaming")
    }

    fun delete(doc: PdfDoc): Boolean {
        val uri = Uri.parse(doc.uri)
        return try {
            if (uri.authority == MediaStore.AUTHORITY) resolver.delete(uri, null, null) > 0
            else DocumentsContract.deleteDocument(resolver, uri)
        } catch (e: Exception) { false }
    }

    fun shareIntent(docs: List<PdfDoc>): Intent {
        val uris = ArrayList(docs.map { Uri.parse(it.uri) })
        val i = if (uris.size == 1) Intent(Intent.ACTION_SEND).putExtra(Intent.EXTRA_STREAM, uris[0])
        else Intent(Intent.ACTION_SEND_MULTIPLE).putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
        i.type = "application/pdf"
        i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        return i
    }

    // ---- output files (visible in Downloads/H PDF and Pictures/H PDF) ------------------------
    fun createPdfOutput(name: String): Uri {
        val v = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, name)
            put(MediaStore.MediaColumns.MIME_TYPE, "application/pdf")
            put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/H PDF")
            put(MediaStore.MediaColumns.IS_PENDING, 1)
        }
        return resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, v) ?: throw IOException("Could not create output file")
    }

    fun createImageOutput(name: String, mime: String): Uri {
        val v = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, name)
            put(MediaStore.MediaColumns.MIME_TYPE, mime)
            put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/H PDF")
            put(MediaStore.MediaColumns.IS_PENDING, 1)
        }
        return resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, v) ?: throw IOException("Could not create image file")
    }

    /** Writes into a pending MediaStore entry; publishes it on success, deletes it on failure. */
    fun writeTo(uri: Uri, block: (OutputStream) -> Unit) {
        try {
            (resolver.openOutputStream(uri) ?: throw IOException("Cannot write output")).use(block)
            val v = ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }
            resolver.update(uri, v, null, null)
        } catch (e: Throwable) {
            try { resolver.delete(uri, null, null) } catch (_: Exception) {}
            throw e
        }
    }
}
