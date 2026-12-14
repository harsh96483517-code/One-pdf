package com.harsh.hpdf

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.harsh.hpdf.data.FilterMode
import com.harsh.hpdf.data.LibraryFolder
import com.harsh.hpdf.data.LibrarySnapshot
import com.harsh.hpdf.data.LibraryStore
import com.harsh.hpdf.data.PdfDoc
import com.harsh.hpdf.data.PdfFileManager
import com.harsh.hpdf.data.PdfOp
import com.harsh.hpdf.data.SortMode
import com.harsh.hpdf.pdf.PasswordRequiredException
import com.harsh.hpdf.pdf.PdfProcessor
import com.harsh.hpdf.pdf.ThumbnailRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class Tab { Recent, Library, Folders }

sealed interface Overlay {
    val key: String
    data class Viewer(val doc: PdfDoc) : Overlay { override val key get() = "viewer:${doc.uri}" }
    data class PageSelect(val op: PdfOp, val doc: PdfDoc) : Overlay { override val key get() = "pages:${op.name}:${doc.uri}" }
    data object Search : Overlay { override val key get() = "search" }
}

class PasswordRequest(val uri: String, val wrong: Boolean, val retry: () -> Unit)

data class UiState(
    val docs: List<PdfDoc> = emptyList(),
    val folders: List<LibraryFolder> = emptyList(),
    val sort: SortMode = SortMode.Date,
    val ascending: Boolean = false,
    val filter: FilterMode = FilterMode.All,
    val tab: Tab = Tab.Library,
    val openFolder: String? = null,
    val selected: List<String> = emptyList(),
    val loading: Boolean = true,
    val scanning: Int = 0,
    val busy: String? = null,
    val busyProgress: Float? = null,
    val overlay: Overlay? = null,
    val passwordRequest: PasswordRequest? = null,
)

fun UiState.selectedDocs(): List<PdfDoc> {
    val map = docs.associateBy { it.uri }
    return selected.mapNotNull { map[it] }
}

sealed interface UiEvent {
    data class Message(val text: String, val actionLabel: String? = null, val openUri: String? = null) : UiEvent
}

class OpOutcome(val message: String, val outputs: List<Uri> = emptyList())

class MainViewModel(app: Application) : AndroidViewModel(app) {
    private val context = app.applicationContext
    val files = PdfFileManager(context)
    val processor = PdfProcessor(context, files)
    val thumbs = ThumbnailRepository(context)
    private val store = LibraryStore(context)

    private val _state = MutableStateFlow(UiState())
    val state: StateFlow<UiState> = _state.asStateFlow()
    private val _events = Channel<UiEvent>(Channel.BUFFERED)
    val events = _events.receiveAsFlow()
    private val saveRequests = Channel<Unit>(Channel.CONFLATED)

    init {
        viewModelScope.launch(Dispatchers.IO) {
            for (u in saveRequests) {
                val s = _state.value
                runCatching { store.save(LibrarySnapshot(s.docs, s.folders, s.sort, s.ascending)) }
            }
        }
        viewModelScope.launch {
            val snap = withContext(Dispatchers.IO) { store.load() }
            _state.update { it.copy(docs = snap.docs, folders = snap.folders, sort = snap.sort, ascending = snap.ascending, loading = false) }
            snap.folders.forEach { refreshFolder(it.uri) }
        }
    }

    private fun persist() { saveRequests.trySend(Unit) }
    private fun mutateDocs(f: (List<PdfDoc>) -> List<PdfDoc>) { _state.update { it.copy(docs = f(it.docs)) }; persist() }
    fun message(text: String) { _events.trySend(UiEvent.Message(text)) }

    // ---- navigation / UI state ---------------------------------------------------------------
    fun setTab(tab: Tab) = _state.update { it.copy(tab = tab, openFolder = null, selected = emptyList()) }
    fun setFilter(f: FilterMode) = _state.update { it.copy(filter = f) }
    fun setSort(sort: SortMode) {
        _state.update { if (it.sort == sort) it.copy(ascending = !it.ascending) else it.copy(sort = sort, ascending = sort == SortMode.Name) }
        persist()
    }
    fun openFolder(uri: String?) = _state.update { it.copy(openFolder = uri, selected = emptyList()) }
    fun openSearch() = _state.update { it.copy(overlay = Overlay.Search) }
    fun closeOverlay() = _state.update { it.copy(overlay = null) }
    fun openViewer(doc: PdfDoc) = _state.update { it.copy(overlay = Overlay.Viewer(doc)) }
    fun openPageSelect(op: PdfOp, doc: PdfDoc) = _state.update { it.copy(overlay = Overlay.PageSelect(op, doc)) }
    fun openByUri(uri: String) {
        val doc = _state.value.docs.firstOrNull { it.uri == uri } ?: return
        openViewer(doc)
    }
    fun openExternal(uri: Uri) {
        viewModelScope.launch {
            val existing = _state.value.docs.firstOrNull { it.uri == uri.toString() }
            val doc = existing ?: withContext(Dispatchers.IO) { files.readMeta(uri) } ?: PdfDoc(uri.toString(), "document.pdf")
            openViewer(doc)
        }
    }

    // ---- selection ---------------------------------------------------------------------------
    fun toggleSelect(uri: String) = _state.update {
        it.copy(selected = if (uri in it.selected) it.selected - uri else it.selected + uri)
    }
    fun clearSelection() = _state.update { it.copy(selected = emptyList()) }

    // ---- documents ---------------------------------------------------------------------------
    fun registerDocuments(uris: List<Uri>, onDone: (List<PdfDoc>) -> Unit = {}) {
        viewModelScope.launch {
            val metas = withContext(Dispatchers.IO) { uris.mapNotNull { u -> files.persist(u); files.readMeta(u) } }
            mutateDocs { cur ->
                val old = cur.associateBy { it.uri }
                val updated = cur.map { d -> metas.firstOrNull { it.uri == d.uri }?.let { m -> d.copy(name = m.name, size = m.size, modified = m.modified) } ?: d }
                updated + metas.filter { it.uri !in old }
            }
            val now = _state.value.docs.associateBy { it.uri }
            onDone(metas.map { now[it.uri] ?: it })
        }
    }

    fun toggleBookmark(docs: List<PdfDoc>) {
        if (docs.isEmpty()) return
        val target = !docs.all { d -> _state.value.docs.firstOrNull { it.uri == d.uri }?.bookmarked == true }
        val uris = docs.map { it.uri }.toSet()
        mutateDocs { cur ->
            val missing = docs.filter { d -> cur.none { it.uri == d.uri } }.map { it.copy(added = System.currentTimeMillis()) }
            (cur + missing).map { if (it.uri in uris) it.copy(bookmarked = target) else it }
        }
        message(if (target) "Bookmarked" else "Bookmark removed")
    }

    fun markOpened(doc: PdfDoc, pageCount: Int) =
        mutateDocs { l -> l.map { if (it.uri == doc.uri) it.copy(lastOpened = System.currentTimeMillis(), pageCount = pageCount) else it } }

    fun saveProgress(uri: String, page: Int, count: Int) =
        mutateDocs { l -> l.map { if (it.uri == uri) it.copy(lastPage = page, pageCount = count) else it } }

    fun rename(doc: PdfDoc, newName: String) {
        viewModelScope.launch {
            try {
                val newUri = withContext(Dispatchers.IO) { files.rename(doc, newName) }
                val meta = withContext(Dispatchers.IO) { files.readMeta(newUri, doc.folderUri) }
                mutateDocs { l -> l.map { if (it.uri == doc.uri) it.copy(uri = newUri.toString(), name = meta?.name ?: newName, size = meta?.size ?: it.size, modified = meta?.modified ?: it.modified) else it } }
                clearSelection()
                message("Renamed")
            } catch (e: Exception) { message("Rename failed: ${e.message}") }
        }
    }

    fun deleteDocs(docs: List<PdfDoc>, deleteFile: Boolean) {
        viewModelScope.launch {
            var failed = 0
            val remove = if (deleteFile) {
                withContext(Dispatchers.IO) { docs.filter { d -> files.delete(d).also { ok -> if (!ok) failed++ } } }
            } else docs
            val uris = remove.map { it.uri }.toSet()
            mutateDocs { l -> l.filterNot { it.uri in uris } }
            clearSelection()
            message(
                when {
                    !deleteFile -> "Removed from library"
                    failed > 0 -> "${remove.size} deleted, $failed could not be deleted from this location"
                    else -> "Deleted"
                }
            )
        }
    }

    // ---- folders -----------------------------------------------------------------------------
    fun addFolder(tree: Uri) {
        viewModelScope.launch {
            val name = withContext(Dispatchers.IO) { files.persist(tree); files.folderName(tree) }
            _state.update { s -> if (s.folders.any { it.uri == tree.toString() }) s else s.copy(folders = s.folders + LibraryFolder(tree.toString(), name)) }
            persist()
            refreshFolder(tree.toString())
        }
    }

    fun removeFolder(tree: String) {
        _state.update { it.copy(folders = it.folders.filterNot { f -> f.uri == tree }, docs = it.docs.filterNot { d -> d.folderUri == tree }, openFolder = null) }
        persist()
        files.release(Uri.parse(tree))
    }

    fun refreshFolder(tree: String) {
        viewModelScope.launch {
            _state.update { it.copy(scanning = it.scanning + 1) }
            try {
                val scanned = withContext(Dispatchers.IO) { files.scanFolder(Uri.parse(tree)) }
                mutateDocs { cur ->
                    val old = cur.associateBy { it.uri }
                    val merged = scanned.map { n -> old[n.uri]?.copy(name = n.name, size = n.size, modified = n.modified, folderUri = tree) ?: n }
                    val keep = merged.map { it.uri }.toSet()
                    cur.filterNot { (it.folderUri == tree && it.uri !in keep) || it.uri in keep } + merged
                }
            } catch (e: Exception) {
                message("Folder unavailable - remove it and add it again")
            } finally {
                _state.update { it.copy(scanning = (it.scanning - 1).coerceAtLeast(0)) }
            }
        }
    }

    // ---- passwords ---------------------------------------------------------------------------
    fun passwordOf(uri: String): String? = processor.passwords[uri]
    fun setPassword(uri: String, pw: String) { processor.passwords[uri] = pw }
    fun dismissPasswordRequest() = _state.update { it.copy(passwordRequest = null) }
    fun submitPassword(pw: String) {
        val req = _state.value.passwordRequest ?: return
        processor.passwords[req.uri] = pw
        _state.update { it.copy(passwordRequest = null) }
        req.retry()
    }

    // ---- PDF operations ----------------------------------------------------------------------
    private fun launchOp(busy: String, retry: () -> Unit, block: suspend ((Float) -> Unit) -> OpOutcome) {
        viewModelScope.launch {
            _state.update { it.copy(busy = busy, busyProgress = null) }
            try {
                val out = block { p -> _state.update { s -> s.copy(busyProgress = p) } }
                val docs = withContext(Dispatchers.IO) { out.outputs.mapNotNull { files.readMeta(it) } }
                if (docs.isNotEmpty()) mutateDocs { it + docs }
                _state.update { it.copy(busy = null, busyProgress = null, overlay = null, selected = emptyList()) }
                _events.trySend(UiEvent.Message(out.message, if (docs.isNotEmpty()) "Open" else null, docs.firstOrNull()?.uri))
            } catch (e: PasswordRequiredException) {
                _state.update { it.copy(busy = null, busyProgress = null, passwordRequest = PasswordRequest(e.uri, processor.passwords.containsKey(e.uri), retry)) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                _state.update { it.copy(busy = null, busyProgress = null) }
                message("Failed: ${e.message ?: e.javaClass.simpleName}")
            }
        }
    }

    fun reverse(doc: PdfDoc): Unit = launchOp("Reversing pages...", { reverse(doc) }) {
        OpOutcome("Saved reversed copy to Downloads/H PDF", listOf(processor.reverse(Uri.parse(doc.uri), doc.name)))
    }

    fun extract(doc: PdfDoc, pages: List<Int>): Unit = launchOp("Extracting pages...", { extract(doc, pages) }) {
        OpOutcome("Extracted ${pages.size} pages to Downloads/H PDF", listOf(processor.extractPages(Uri.parse(doc.uri), doc.name, pages)))
    }

    fun deletePages(doc: PdfDoc, pages: List<Int>): Unit = launchOp("Deleting pages...", { deletePages(doc, pages) }) {
        OpOutcome("Saved copy without ${pages.size} pages to Downloads/H PDF", listOf(processor.deletePages(Uri.parse(doc.uri), doc.name, pages)))
    }

    fun protect(doc: PdfDoc, password: String): Unit = launchOp("Protecting PDF...", { protect(doc, password) }) {
        OpOutcome("Saved protected copy to Downloads/H PDF", listOf(processor.protect(Uri.parse(doc.uri), doc.name, password)))
    }

    fun merge(docs: List<PdfDoc>): Unit = launchOp("Merging PDFs...", { merge(docs) }) {
        OpOutcome("Merged ${docs.size} PDFs into Downloads/H PDF", listOf(processor.merge(docs.map { Uri.parse(it.uri) })))
    }

    fun exportPages(doc: PdfDoc, pages: List<Int>, png: Boolean): Unit = launchOp("Exporting pages...", { exportPages(doc, pages, png) }) { progress ->
        val n = processor.exportPages(Uri.parse(doc.uri), doc.name, pages, png, progress)
        OpOutcome("Exported $n ${if (png) "PNG" else "JPEG"} images to Pictures/H PDF")
    }

    fun imagesToPdf(images: List<Uri>): Unit = launchOp("Creating PDF...", { imagesToPdf(images) }) { progress ->
        OpOutcome("PDF created in Downloads/H PDF", listOf(processor.imagesToPdf(images, progress)))
    }
}
