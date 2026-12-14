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
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream
import com.tom_roush.pdfbox.pdmodel.common.PDRectangle
import com.tom_roush.pdfbox.pdmodel.font.PDType1Font
import com.tom_roush.pdfbox.pdmodel.graphics.image.JPEGFactory
import com.tom_roush.pdfbox.pdmodel.graphics.image.LosslessFactory
import com.tom_roush.pdfbox.pdmodel.graphics.state.PDExtendedGraphicsState
import com.tom_roush.pdfbox.pdmodel.interactive.form.PDCheckBox
import com.tom_roush.pdfbox.pdmodel.interactive.form.PDChoice
import com.tom_roush.pdfbox.pdmodel.interactive.form.PDRadioButton
import com.tom_roush.pdfbox.pdmodel.interactive.form.PDTextField
import android.graphics.Typeface
import android.text.Layout
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.StaticLayout
import android.text.TextPaint
import android.text.style.RelativeSizeSpan
import android.text.style.StyleSpan
import java.io.File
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


    // =========================================================================================
    // Extra tools
    // =========================================================================================

    /** "1-3, 5, 8-10" -> zero-based page list in typed order (ranges may run backwards). Blank = [allWhenBlank]. */
    fun parsePages(spec: String, count: Int, allWhenBlank: Boolean): List<Int> {
        val t = spec.trim()
        if (t.isEmpty()) return if (allWhenBlank) (0 until count).toList() else throw IOException("Enter at least one page")
        val out = ArrayList<Int>()
        for (raw in t.split(',', ';', ' ').map { it.trim() }.filter { it.isNotEmpty() }) {
            val parts = raw.split('-')
            val a = parts[0].toIntOrNull()
            val b = if (parts.size == 1) a else parts.getOrNull(1)?.toIntOrNull()
            if (a == null || b == null || parts.size > 2) throw IOException("\"$raw\" is not a valid page or range")
            if (a !in 1..count || b !in 1..count) throw IOException("Page ${if (a !in 1..count) a else b} is out of range (this PDF has $count pages)")
            if (a <= b) for (i in a..b) out += i - 1 else for (i in a downTo b) out += i - 1
        }
        return out
    }

    suspend fun rotate(src: Uri, srcName: String, spec: String, angle: Int): Uri = withContext(Dispatchers.IO) {
        openDoc(src).use { doc ->
            val pages = parsePages(spec, doc.numberOfPages, true).distinct()
            for (i in pages) {
                val p = doc.getPage(i)
                p.setRotation((((p.getRotation() + angle) % 360) + 360) % 360)
            }
            save("${baseName(srcName)}_rotated.pdf") { doc.save(it) }
        }
    }

    /** Typed pages go first (in the typed order); every page you did not mention follows in its original order. */
    suspend fun reorder(src: Uri, srcName: String, spec: String): Uri = withContext(Dispatchers.IO) {
        openDoc(src).use { doc ->
            val n = doc.numberOfPages
            val first = parsePages(spec, n, false).distinct()
            val order = first + (0 until n).filter { it !in first }
            PDDocument().use { out ->
                order.forEach { out.importPage(doc.getPage(it)) }
                save("${baseName(srcName)}_reordered.pdf") { out.save(it) }
            }
        }
    }

    suspend fun split(src: Uri, srcName: String, every: Int): List<Uri> = withContext(Dispatchers.IO) {
        if (every < 1) throw IOException("Choose at least 1 page per part")
        openDoc(src).use { doc ->
            val n = doc.numberOfPages
            val parts = (n + every - 1) / every
            if (parts < 2) throw IOException("This PDF has only $n pages; nothing to split with $every per part")
            if (parts > 200) throw IOException("That would create $parts files. Choose a larger part size.")
            val uris = ArrayList<Uri>()
            for (k in 0 until parts) {
                PDDocument().use { out ->
                    for (i in k * every until minOf(n, (k + 1) * every)) out.importPage(doc.getPage(i))
                    uris += save("${baseName(srcName)}_part${k + 1}.pdf") { out.save(it) }
                }
            }
            uris
        }
    }

    /** Re-encodes every page as a JPEG. Text becomes an image (no longer searchable); only saved when it is really smaller. */
    suspend fun compress(src: Uri, srcName: String, quality: Float, targetWidthPx: Int, onProgress: (Float) -> Unit): Uri =
        withContext(Dispatchers.IO) {
            val srcSize = files.readMeta(src)?.size ?: 0L
            val session = try { PdfRenderSession.open(context, src, passwords[src.toString()]) }
            catch (e: PdfLockedException) { throw PasswordRequiredException(src.toString()) }
            val tmp = File.createTempFile("compress", ".pdf", context.cacheDir)
            try {
                session.use { s ->
                    PDDocument().use { out ->
                        for (i in 0 until s.pageCount) {
                            val (wPt, hPt) = s.pageSize(i)
                            val bmp = s.render(i, targetWidthPx) ?: throw IOException("Rendering was cancelled")
                            val img = JPEGFactory.createFromImage(out, bmp, quality)
                            val page = PDPage(PDRectangle(wPt, hPt))
                            out.addPage(page)
                            PDPageContentStream(out, page).use { cs -> cs.drawImage(img, 0f, 0f, wPt, hPt) }
                            onProgress((i + 1f) / s.pageCount)
                        }
                        out.save(tmp)
                    }
                }
                if (srcSize > 0 && tmp.length() >= srcSize * 0.95) {
                    throw IOException("This PDF is already compact: compressing would not make it noticeably smaller.")
                }
                save("${baseName(srcName)}_compressed.pdf") { o -> tmp.inputStream().use { it.copyTo(o) } }
            } finally {
                tmp.delete()
            }
        }

    /** Saves a copy without any password. Needs the password first when the file is encrypted (see PasswordRequiredException). */
    suspend fun unlock(src: Uri, srcName: String): Uri = withContext(Dispatchers.IO) {
        openDoc(src).use { doc ->
            if (!doc.isEncrypted) throw IOException("This PDF is not password protected.")
            save("${baseName(srcName)}_unlocked.pdf") { doc.save(it) }
        }
    }

    suspend fun watermark(src: Uri, srcName: String, text: String, opacity: Float): Uri = withContext(Dispatchers.IO) {
        if (text.isBlank()) throw IOException("Enter the watermark text")
        openDoc(src).use { doc ->
            val font = PDType1Font.HELVETICA_BOLD
            val unit = try { font.getStringWidth(text) / 1000f } catch (e: IllegalArgumentException) {
                throw IOException("Watermark text supports Latin letters, digits and common symbols only")
            }
            val gs = PDExtendedGraphicsState().apply {
                setNonStrokingAlphaConstant(opacity)
                setStrokingAlphaConstant(opacity)
            }
            val theta = Math.toRadians(45.0)
            for (page in doc.pages) {
                val box = page.getMediaBox()
                val w = box.getWidth(); val h = box.getHeight()
                val diag = Math.sqrt((w * w + h * h).toDouble()).toFloat()
                val size = (0.62f * diag / unit).coerceIn(14f, 140f)
                val tw = unit * size
                val cx = box.getLowerLeftX() + w / 2; val cy = box.getLowerLeftY() + h / 2
                val tx = cx - (tw / 2) * Math.cos(theta).toFloat() + (size * 0.3f) * Math.sin(theta).toFloat()
                val ty = cy - (tw / 2) * Math.sin(theta).toFloat() - (size * 0.3f) * Math.cos(theta).toFloat()
                PDPageContentStream(doc, page, PDPageContentStream.AppendMode.APPEND, true, true).use { cs ->
                    cs.setGraphicsStateParameters(gs)
                    cs.setNonStrokingColor(0.45f, 0.45f, 0.5f)
                    cs.beginText()
                    cs.setFont(font, size)
                    cs.setTextMatrix(com.tom_roush.pdfbox.util.Matrix.getRotateInstance(theta, tx, ty))
                    cs.showText(text)
                    cs.endText()
                }
            }
            save("${baseName(srcName)}_watermarked.pdf") { doc.save(it) }
        }
    }

    /** position: 0 = bottom centre, 1 = bottom right, 2 = bottom left. */
    suspend fun pageNumbers(src: Uri, srcName: String, position: Int, withTotal: Boolean, startAt: Int): Uri =
        withContext(Dispatchers.IO) {
            openDoc(src).use { doc ->
                val font = PDType1Font.HELVETICA
                val total = doc.numberOfPages
                doc.pages.forEachIndexed { i, page ->
                    val label = if (withTotal) "${startAt + i} / ${startAt + total - 1}" else "${startAt + i}"
                    val box = page.getMediaBox()
                    val tw = font.getStringWidth(label) / 1000f * 10f
                    val x = when (position) {
                        1 -> box.getUpperRightX() - tw - 36f
                        2 -> box.getLowerLeftX() + 36f
                        else -> box.getLowerLeftX() + (box.getWidth() - tw) / 2
                    }
                    PDPageContentStream(doc, page, PDPageContentStream.AppendMode.APPEND, true, true).use { cs ->
                        cs.setNonStrokingColor(0.25f, 0.25f, 0.28f)
                        cs.beginText()
                        cs.setFont(font, 10f)
                        cs.newLineAtOffset(x, box.getLowerLeftY() + 20f)
                        cs.showText(label)
                        cs.endText()
                    }
                }
                save("${baseName(srcName)}_numbered.pdf") { doc.save(it) }
            }
        }

    /**
     * Places a drawn signature image on one page. This is a VISUAL signature (like stamping a drawing);
     * it is not a cryptographic digital signature.
     * position: 0 = bottom right, 1 = bottom centre, 2 = bottom left.
     */
    suspend fun sign(src: Uri, srcName: String, pageIndex: Int, signature: Bitmap, position: Int): Uri =
        withContext(Dispatchers.IO) {
            openDoc(src).use { doc ->
                val idx = if (pageIndex < 0) doc.numberOfPages - 1 else pageIndex
                if (idx !in 0 until doc.numberOfPages) throw IOException("That page does not exist (this PDF has ${doc.numberOfPages} pages)")
                val page = doc.getPage(idx)
                val box = page.getMediaBox()
                val img = LosslessFactory.createFromImage(doc, signature)
                val w = box.getWidth() * 0.30f
                val h = w * signature.height.toFloat() / signature.width.toFloat()
                val x = when (position) {
                    1 -> box.getLowerLeftX() + (box.getWidth() - w) / 2
                    2 -> box.getLowerLeftX() + 36f
                    else -> box.getUpperRightX() - w - 36f
                }
                PDPageContentStream(doc, page, PDPageContentStream.AppendMode.APPEND, true, true).use { cs ->
                    cs.drawImage(img, x, box.getLowerLeftY() + 48f, w, h)
                }
                save("${baseName(srcName)}_signed.pdf") { doc.save(it) }
            }
        }

    enum class FieldKind { Text, Check, Choice }
    class FormField(val name: String, val kind: FieldKind, val value: String, val options: List<String> = emptyList())

    suspend fun formFields(src: Uri): List<FormField> = withContext(Dispatchers.IO) {
        openDoc(src).use { doc ->
            val form = doc.documentCatalog.acroForm ?: return@use emptyList<FormField>()
            val out = ArrayList<FormField>()
            for (f in form.fieldTree) {
                val name = f.getFullyQualifiedName() ?: continue
                when (f) {
                    is PDTextField -> out += FormField(name, FieldKind.Text, f.getValue() ?: "")
                    is PDCheckBox -> out += FormField(name, FieldKind.Check, if (f.isChecked()) "true" else "false")
                    is PDChoice -> out += FormField(name, FieldKind.Choice, f.getValue().firstOrNull() ?: "", f.getOptions())
                    is PDRadioButton -> out += FormField(name, FieldKind.Choice, f.getValue() ?: "", f.getOnValues().toList())
                    else -> {}
                }
            }
            out
        }
    }

    /** Returns the new file plus how many fields could not be written. */
    suspend fun fillForm(src: Uri, srcName: String, values: Map<String, String>): Pair<Uri, Int> = withContext(Dispatchers.IO) {
        openDoc(src).use { doc ->
            val form = doc.documentCatalog.acroForm ?: throw IOException("This PDF has no fillable form")
            var failed = 0
            for ((name, v) in values) {
                try {
                    when (val f = form.getField(name)) {
                        is PDCheckBox -> if (v == "true") f.check() else f.unCheck()
                        null -> failed++
                        else -> f.setValue(v)
                    }
                } catch (e: Exception) { failed++ }
            }
            form.setNeedAppearances(true)
            save("${baseName(srcName)}_filled.pdf") { doc.save(it) } to failed
        }
    }

    /** Byte-for-byte copy (keeps encryption and everything else). */
    suspend fun duplicate(src: Uri, srcName: String): Uri = withContext(Dispatchers.IO) {
        val input = context.contentResolver.openInputStream(src) ?: throw IOException("Cannot read the PDF")
        input.use { i -> save("${baseName(srcName)}_copy.pdf") { o -> i.copyTo(o) } }
    }

    /** Simple text document -> paginated A4 PDF. */
    suspend fun textToPdf(title: String, body: String): Uri = withContext(Dispatchers.IO) {
        if (body.isBlank() && title.isBlank()) throw IOException("Write something first")
        val pageW = 595; val pageH = 842; val margin = 48
        val contentW = pageW - 2 * margin; val contentH = pageH - 2 * margin
        val text = SpannableStringBuilder()
        if (title.isNotBlank()) {
            text.append(title.trim()).append("\n\n")
            text.setSpan(StyleSpan(Typeface.BOLD), 0, title.trim().length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            text.setSpan(RelativeSizeSpan(1.5f), 0, title.trim().length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        }
        text.append(body)
        val paint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 12f; color = Color.BLACK }
        val layout = StaticLayout.Builder.obtain(text, 0, text.length, paint, contentW)
            .setLineSpacing(0f, 1.25f).setAlignment(Layout.Alignment.ALIGN_NORMAL).build()
        val pdf = PdfDocument()
        try {
            var start = 0
            var pageNo = 1
            do {
                val topY = layout.getLineTop(start)
                var end = start
                while (end < layout.lineCount && layout.getLineBottom(end) - topY <= contentH) end++
                if (end == start && start < layout.lineCount) end++
                val page = pdf.startPage(PdfDocument.PageInfo.Builder(pageW, pageH, pageNo).create())
                val c = page.canvas
                c.drawColor(Color.WHITE)
                if (layout.lineCount > 0) {
                    c.save()
                    c.translate(margin.toFloat(), (margin - topY).toFloat())
                    c.clipRect(0f, topY.toFloat(), contentW.toFloat(), layout.getLineBottom(end - 1).toFloat())
                    layout.draw(c)
                    c.restore()
                }
                pdf.finishPage(page)
                start = end
                pageNo++
            } while (start < layout.lineCount)
            save("Note_${stamp()}.pdf") { pdf.writeTo(it) }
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
