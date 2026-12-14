package com.harsh.hpdf

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.harsh.hpdf.data.PdfDoc
import com.harsh.hpdf.data.PdfOp
import com.harsh.hpdf.glass.ComposeBackdropHost
import com.harsh.hpdf.glass.rememberPlusTurn
import com.harsh.hpdf.glass.rememberViewThemeColors
import com.harsh.hpdf.pdf.PdfPrint
import com.harsh.hpdf.ui.BottomGlassNavigation
import com.harsh.hpdf.ui.BusyOverlay
import com.harsh.hpdf.ui.DialogState
import com.harsh.hpdf.ui.DockBottomGap
import com.harsh.hpdf.ui.DockHeight
import com.harsh.hpdf.ui.DocActions
import com.harsh.hpdf.ui.FolderScreen
import com.harsh.hpdf.ui.HColors
import com.harsh.hpdf.ui.HPdfDialogs
import com.harsh.hpdf.ui.LibraryScreen
import com.harsh.hpdf.ui.LocalThumbs
import com.harsh.hpdf.ui.PageSelectScreen
import com.harsh.hpdf.ui.PdfViewerScreen
import com.harsh.hpdf.ui.PlusSheet
import com.harsh.hpdf.ui.SearchScreen
import com.harsh.hpdf.ui.SelectionBar
import com.harsh.hpdf.ui.SheetItem
import com.harsh.hpdf.ui.ToolDialog
import com.harsh.hpdf.ui.ToolDialogs
import com.harsh.hpdf.ui.ToolsSheet
import com.harsh.hpdf.ui.libraryDocs
import com.harsh.hpdf.ui.recentDocs
import java.io.File

@Composable
fun HPdfApp(vm: MainViewModel) {
    val state by vm.state.collectAsStateWithLifecycle()
    val colors = rememberViewThemeColors()
    val ctx = LocalContext.current
    val snackbar = remember { SnackbarHostState() }
    val dialogs = remember { DialogState() }
    var plusOpen by remember { mutableStateOf(false) }
    var toolsOpen by remember { mutableStateOf(false) }
    var toolsTarget by remember { mutableStateOf<PdfDoc?>(null) }
    var pendingOp by remember { mutableStateOf<PdfOp?>(null) }
    var scanPages by remember { mutableStateOf(listOf<Uri>()) }
    var scanTarget by remember { mutableStateOf<Uri?>(null) }

    LaunchedEffect(Unit) {
        vm.events.collect { ev ->
            when (ev) {
                is UiEvent.Message -> {
                    snackbar.currentSnackbarData?.dismiss()
                    val r = snackbar.showSnackbar(ev.text, ev.actionLabel, duration = SnackbarDuration.Short)
                    if (r == SnackbarResult.ActionPerformed && ev.openUri != null) vm.openByUri(ev.openUri)
                }
            }
        }
    }

    // ---- operation routing ---------------------------------------------------------------
    fun proceed(op: PdfOp, doc: PdfDoc) {
        when (op) {
            PdfOp.Reverse -> vm.reverse(doc)
            PdfOp.Protect -> dialogs.protect = doc
            PdfOp.Merge -> {}
            PdfOp.Extract, PdfOp.DeletePages, PdfOp.ExportPng, PdfOp.ExportJpeg -> vm.openPageSelect(op, doc)
            PdfOp.Rotate -> dialogs.tool = ToolDialog.Rotate(doc)
            PdfOp.Reorder -> dialogs.tool = ToolDialog.Reorder(doc)
            PdfOp.Split -> dialogs.tool = ToolDialog.Split(doc)
            PdfOp.Compress -> dialogs.tool = ToolDialog.Compress(doc)
            PdfOp.Watermark -> dialogs.tool = ToolDialog.Watermark(doc)
            PdfOp.PageNumbers -> dialogs.tool = ToolDialog.PageNumbers(doc)
            PdfOp.Sign -> dialogs.tool = ToolDialog.Sign(doc)
            PdfOp.Unlock -> vm.unlock(doc)
            PdfOp.FillForm -> vm.loadForm(doc) { fields -> dialogs.tool = ToolDialog.Form(doc, fields) }
            PdfOp.Duplicate -> vm.duplicate(doc)
            PdfOp.Print -> runCatching { PdfPrint.print(ctx, Uri.parse(doc.uri), doc.name) }
                .onFailure { vm.message("Could not start printing") }
        }
    }

    val pdfMime = arrayOf("application/pdf")
    val openOne = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) vm.registerDocuments(listOf(uri)) { docs -> docs.firstOrNull()?.let { vm.openViewer(it) } }
    }
    val importMany = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        if (uris.isNotEmpty()) vm.registerDocuments(uris) { docs -> vm.message("Added ${docs.size} PDF${if (docs.size == 1) "" else "s"} to your library") }
    }
    val pickImages = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia()) { uris ->
        if (uris.isNotEmpty()) vm.imagesToPdf(uris)
    }
    val pickOne = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        val op = pendingOp
        pendingOp = null
        if (uri != null && op != null) vm.registerDocuments(listOf(uri)) { docs -> docs.firstOrNull()?.let { proceed(op, it) } }
    }
    val pickMerge = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        if (uris.size >= 2) vm.registerDocuments(uris) { docs -> vm.merge(docs) }
        else if (uris.isNotEmpty()) vm.message("Pick at least two PDFs to merge")
    }
    val pickFolder = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri -> uri?.let { vm.addFolder(it) } }
    val takePicture = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        val u = scanTarget
        scanTarget = null
        if (ok && u != null) scanPages = scanPages + u
        if (scanPages.isNotEmpty()) dialogs.tool = ToolDialog.ScanPrompt(scanPages.size)
    }

    fun launchScan() {
        try {
            val dir = File(ctx.cacheDir, "scans").apply { mkdirs() }
            val f = File(dir, "scan_${System.currentTimeMillis()}.jpg").apply { createNewFile() }
            val u = FileProvider.getUriForFile(ctx, "${ctx.packageName}.fileprovider", f)
            scanTarget = u
            takePicture.launch(u)
        } catch (e: Exception) {
            vm.message("No camera app is available on this device")
        }
    }

    fun startOp(op: PdfOp, target: PdfDoc? = null) {
        toolsOpen = false
        val sel = state.selectedDocs()
        when {
            op == PdfOp.Merge -> if (sel.size >= 2) { vm.merge(sel); vm.clearSelection() } else pickMerge.launch(pdfMime)
            target != null -> proceed(op, target)
            sel.size == 1 -> proceed(op, sel[0])
            else -> { pendingOp = op; pickOne.launch(pdfMime) }
        }
    }

    val actions = DocActions(
        selectionMode = state.selected.isNotEmpty(),
        onOpen = { vm.openViewer(it) },
        onToggleSelect = { vm.toggleSelect(it.uri) },
        onBookmark = { vm.toggleBookmark(listOf(it)) },
        onRename = { dialogs.rename = it },
        onShare = { d -> runCatching { ctx.startActivity(Intent.createChooser(vm.files.shareIntent(listOf(d)), null)) } },
        onDelete = { dialogs.delete = listOf(it) },
        onInfo = { dialogs.info = it },
        onOp = { op, doc -> proceed(op, doc) },
        onMove = { dialogs.tool = ToolDialog.Move(listOf(it)) },
        onTools = { toolsTarget = it; toolsOpen = true },
    )

    val plusItems = listOf(
        SheetItem(R.drawable.ic_book, "Open PDF", "Pick one PDF and read it now") { plusOpen = false; openOne.launch(pdfMime) },
        SheetItem(R.drawable.ic_description, "Import multiple PDFs", "Add several PDFs to your library") { plusOpen = false; importMany.launch(pdfMime) },
        SheetItem(R.drawable.ic_folder_outline, "Import folder", "Browse every PDF inside a storage folder") { plusOpen = false; pickFolder.launch(null) },
        SheetItem(R.drawable.ic_create_new_folder, "Create folder", "Organise PDFs inside H PDF") { plusOpen = false; dialogs.tool = ToolDialog.NewFolder },
        SheetItem(R.drawable.ic_scan, "Scan document", "Photograph pages and turn them into a PDF") { plusOpen = false; launchScan() },
        SheetItem(R.drawable.ic_note, "Create PDF", "Write text and save it as a PDF") { plusOpen = false; dialogs.tool = ToolDialog.CreatePdf },
        SheetItem(R.drawable.ic_image, "Import images", "Combine photos into one PDF") {
            plusOpen = false
            pickImages.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
        },
        SheetItem(R.drawable.ic_tools, "PDF tools", "Merge, split, compress, sign and more") { plusOpen = false; toolsTarget = null; toolsOpen = true },
    )

    BackHandler(enabled = state.selected.isNotEmpty() && state.overlay == null) { vm.clearSelection() }
    BackHandler(enabled = state.selected.isEmpty() && state.overlay == null && state.tab == Tab.Folders && state.openFolder != null) { vm.openFolder(null) }
    BackHandler(enabled = state.selected.isEmpty() && state.overlay == null && state.tab != Tab.Library && state.openFolder == null) { vm.setTab(Tab.Library) }

    val navInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val dockReserve = navInset + DockHeight + DockBottomGap + 10.dp
    val plusTurn = rememberPlusTurn(plusOpen)

    CompositionLocalProvider(LocalThumbs provides vm.thumbs) {
        Box(Modifier.fillMaxSize().background(HColors.Background)) {
            ComposeBackdropHost(
                surface = colors.surface,
                modifier = Modifier.fillMaxSize(),
                background = {
                    AnimatedContent(
                        targetState = state.tab,
                        transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(140)) },
                        label = "tabs",
                    ) { tab ->
                        val pad = dockReserve + 12.dp
                        when (tab) {
                            Tab.Library -> LibraryScreen(false, libraryDocs(state), state, vm::setFilter, vm::setSort, vm::setListView, vm::clearHistory, actions, { openOne.launch(pdfMime) }, pad, Modifier.fillMaxSize())
                            Tab.Recent -> LibraryScreen(true, recentDocs(state), state, vm::setFilter, vm::setSort, vm::setListView, vm::clearHistory, actions, { openOne.launch(pdfMime) }, pad, Modifier.fillMaxSize())
                            Tab.Folders -> FolderScreen(
                                state, actions,
                                onImportFolder = { pickFolder.launch(null) },
                                onCreateFolder = { dialogs.tool = ToolDialog.NewFolder },
                                onOpenFolder = { vm.openFolder(it) },
                                onRefresh = { vm.refreshFolder(it) },
                                onRename = { dialogs.tool = ToolDialog.RenameFolder(it) },
                                onRemove = { vm.removeFolder(it) },
                                onSort = vm::setSort, onListView = vm::setListView,
                                bottomPadding = pad, modifier = Modifier.fillMaxSize(),
                            )
                            Tab.Search -> SearchScreen(
                                state, actions, vm::setQuery,
                                onOpenFolder = { vm.setTab(Tab.Folders); vm.openFolder(it) },
                                dockReserve = dockReserve, modifier = Modifier.fillMaxSize(),
                            )
                        }
                    }
                },
                glass = { backdrop ->
                    val selecting = state.selected.isNotEmpty()
                    AnimatedVisibility(
                        visible = !selecting, modifier = Modifier.align(Alignment.BottomCenter),
                        enter = fadeIn() + slideInVertically { it }, exit = fadeOut() + slideOutVertically { it },
                    ) {
                        Box(Modifier.fillMaxSize()) {
                            BottomGlassNavigation(
                                backdrop = backdrop, colors = colors, selectedIndex = state.tab.ordinal,
                                onSelect = { plusOpen = false; vm.setTab(Tab.entries[it]) },
                                onPlus = { plusOpen = true }, plusTurn = plusTurn,
                            )
                        }
                    }
                    AnimatedVisibility(
                        visible = selecting, modifier = Modifier.align(Alignment.BottomCenter),
                        enter = fadeIn() + slideInVertically { it }, exit = fadeOut() + slideOutVertically { it },
                    ) {
                        Box(Modifier.fillMaxSize()) {
                            val sel = state.selectedDocs()
                            SelectionBar(
                                backdrop, colors, state.selected.size,
                                onClear = { vm.clearSelection() },
                                onBookmark = { vm.toggleBookmark(sel) },
                                onShare = { runCatching { ctx.startActivity(Intent.createChooser(vm.files.shareIntent(sel), null)) } },
                                onMove = { dialogs.tool = ToolDialog.Move(sel) },
                                onMerge = if (sel.size >= 2) ({ vm.merge(sel); vm.clearSelection() }) else null,
                                onDelete = { dialogs.delete = sel },
                            )
                        }
                    }
                },
            )

            // ---- full screen overlays (viewer, page picker) -------------------------------------
            AnimatedContent(
                targetState = state.overlay,
                transitionSpec = {
                    if (targetState != null) (slideInHorizontally(tween(260)) { it / 4 } + fadeIn(tween(260))) togetherWith fadeOut(tween(160))
                    else fadeIn(tween(160)) togetherWith (slideOutHorizontally(tween(220)) { it / 4 } + fadeOut(tween(220)))
                },
                contentKey = { it?.key },
                label = "overlay",
            ) { ov ->
                when (ov) {
                    is Overlay.Viewer -> PdfViewerScreen(
                        doc = ov.doc, vm = vm,
                        bookmarked = state.docs.firstOrNull { it.uri == ov.doc.uri }?.bookmarked == true,
                        onBack = { vm.closeOverlay() },
                        onInfo = { dialogs.info = ov.doc },
                        onPrint = { proceed(PdfOp.Print, ov.doc) },
                    )
                    is Overlay.PageSelect -> PageSelectScreen(ov.op, ov.doc, vm) { vm.closeOverlay() }
                    null -> Box(Modifier.size(0.dp))
                }
            }

            if (plusOpen) PlusSheet(plusItems) { plusOpen = false }
            if (toolsOpen) ToolsSheet(toolsTarget?.title, { op -> startOp(op, toolsTarget) }) { toolsOpen = false }

            state.busy?.let { BusyOverlay(it, state.busyProgress) }
            HPdfDialogs(state, dialogs, vm)
            ToolDialogs(
                dialogs, state, vm,
                onScanMore = { dialogs.tool = null; launchScan() },
                onScanFinish = { val p = scanPages; scanPages = emptyList(); dialogs.tool = null; vm.imagesToPdf(p) },
                onScanDiscard = { scanPages = emptyList(); dialogs.tool = null },
            )

            SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 92.dp))
        }
    }
}
