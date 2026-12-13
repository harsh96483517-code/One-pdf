package com.harsh.hpdf

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.harsh.hpdf.data.PdfDoc
import com.harsh.hpdf.data.PdfOp
import com.harsh.hpdf.glass.ComposeBackdropHost
import com.harsh.hpdf.glass.DrawableIcon
import com.harsh.hpdf.glass.GlassCircleButton
import com.harsh.hpdf.glass.GlassMenuEntry
import com.harsh.hpdf.glass.GlassPopupMenu
import com.harsh.hpdf.glass.rememberPlusTurn
import com.harsh.hpdf.glass.rememberViewThemeColors
import com.harsh.hpdf.ui.BottomGlassNavigation
import com.harsh.hpdf.ui.BusyOverlay
import com.harsh.hpdf.ui.DialogState
import com.harsh.hpdf.ui.DocActions
import com.harsh.hpdf.ui.FolderScreen
import com.harsh.hpdf.ui.GlassPill
import com.harsh.hpdf.ui.HColors
import com.harsh.hpdf.ui.HPdfDialogs
import com.harsh.hpdf.ui.LibraryScreen
import com.harsh.hpdf.ui.LocalThumbs
import com.harsh.hpdf.ui.PageSelectScreen
import com.harsh.hpdf.ui.PdfViewerScreen
import com.harsh.hpdf.ui.SearchScreen
import com.harsh.hpdf.ui.VIcon
import com.harsh.hpdf.ui.libraryDocs
import com.harsh.hpdf.ui.pressScale
import com.harsh.hpdf.ui.recentDocs

@Composable
fun HPdfApp(vm: MainViewModel) {
    val state by vm.state.collectAsStateWithLifecycle()
    val colors = rememberViewThemeColors()
    val ctx = LocalContext.current
    val snackbar = remember { SnackbarHostState() }
    val dialogs = remember { DialogState() }
    var menuOpen by remember { mutableStateOf(false) }
    var pendingOp by remember { mutableStateOf<PdfOp?>(null) }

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
            else -> vm.openPageSelect(op, doc)
        }
    }

    val openPdfs = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        if (uris.isNotEmpty()) vm.registerDocuments(uris) { docs -> if (docs.size == 1) vm.openViewer(docs[0]) }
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

    val pdfMime = arrayOf("application/pdf")
    fun startOp(op: PdfOp) {
        menuOpen = false
        val sel = state.selectedDocs()
        if (op == PdfOp.Merge) {
            if (sel.size >= 2) vm.merge(sel) else pickMerge.launch(pdfMime)
        } else if (sel.size == 1) {
            proceed(op, sel[0])
        } else {
            pendingOp = op
            pickOne.launch(pdfMime)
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
    )

    val menuEntries = listOf(
        GlassMenuEntry("Open PDF", R.drawable.ic_folder_outline) { menuOpen = false; openPdfs.launch(pdfMime) },
        GlassMenuEntry("Images to PDF", R.drawable.ic_image) {
            menuOpen = false
            pickImages.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
        },
        GlassMenuEntry("Extract pages", R.drawable.ic_extract) { startOp(PdfOp.Extract) },
        GlassMenuEntry("Delete pages", R.drawable.ic_delete) { startOp(PdfOp.DeletePages) },
        GlassMenuEntry("Reverse page order", R.drawable.ic_swap_vert) { startOp(PdfOp.Reverse) },
        GlassMenuEntry("Merge PDFs", R.drawable.ic_merge) { startOp(PdfOp.Merge) },
        GlassMenuEntry("Protect with password", R.drawable.ic_lock) { startOp(PdfOp.Protect) },
        GlassMenuEntry("Export pages as PNG", R.drawable.ic_image) { startOp(PdfOp.ExportPng) },
        GlassMenuEntry("Export pages as JPEG", R.drawable.ic_image) { startOp(PdfOp.ExportJpeg) },
    )

    BackHandler(enabled = menuOpen) { menuOpen = false }
    BackHandler(enabled = !menuOpen && state.selected.isNotEmpty() && state.overlay == null) { vm.clearSelection() }
    BackHandler(enabled = !menuOpen && state.selected.isEmpty() && state.overlay == null && state.openFolder != null) { vm.openFolder(null) }

    val navInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val topInset = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val scrim by animateFloatAsState(if (menuOpen) 0.32f else 0f, tween(220), label = "scrim")
    val plusTurn = rememberPlusTurn(menuOpen)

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
                        when (tab) {
                            Tab.Library -> LibraryScreen("Library", libraryDocs(state), state, true, vm::setFilter, actions, { openPdfs.launch(pdfMime) }, Modifier.fillMaxSize())
                            Tab.Recent -> LibraryScreen("Recent", recentDocs(state), state, false, vm::setFilter, actions, { openPdfs.launch(pdfMime) }, Modifier.fillMaxSize())
                            Tab.Folders -> FolderScreen(
                                state, actions,
                                onAddFolder = { pickFolder.launch(null) },
                                onOpenFolder = { vm.openFolder(it) },
                                onRefresh = { vm.refreshFolder(it) },
                                onRemove = { vm.removeFolder(it) },
                                onAddPdf = { openPdfs.launch(pdfMime) },
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                    }
                    // Dimming sits in the backdrop so the glass blurs the dimmed content (like the reference).
                    Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = scrim)))
                },
                glass = { backdrop ->
                    if (menuOpen) {
                        Box(
                            Modifier.fillMaxSize().clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { menuOpen = false }
                        )
                    }

                    // Top-right round button (opens the same action menu)
                    AnimatedVisibility(
                        visible = state.selected.isEmpty(),
                        modifier = Modifier.align(Alignment.TopEnd).padding(end = 18.dp, top = (topInset - 18.dp).coerceAtLeast(8.dp)),
                        enter = fadeIn(), exit = fadeOut(),
                    ) {
                        GlassCircleButton(
                            backdrop, onClick = { menuOpen = !menuOpen }, colors = colors,
                            modifier = Modifier.pressScale().border(1.dp, Color(0x2E000000), CircleShape), size = 46,
                        ) { DrawableIcon(R.drawable.ic_more_vert, colors.onSurface, Modifier.size(24.dp)) }
                    }

                    // Multi-select action bar
                    AnimatedVisibility(
                        visible = state.selected.isNotEmpty(),
                        modifier = Modifier.align(Alignment.TopCenter).padding(top = topInset + 8.dp, start = 14.dp, end = 14.dp),
                        enter = fadeIn(), exit = fadeOut(),
                    ) {
                        val sel = state.selectedDocs()
                        GlassPill(backdrop, colors, Modifier.fillMaxWidth().height(56.dp), RoundedCornerShape(28.dp)) {
                            Row(Modifier.fillMaxWidth().padding(horizontal = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                                SelIcon(R.drawable.ic_close) { vm.clearSelection() }
                                Text("${state.selected.size} selected", fontSize = 16.sp, fontWeight = FontWeight.Medium, color = HColors.Ink, modifier = Modifier.weight(1f).padding(start = 4.dp))
                                SelIcon(R.drawable.ic_bookmark_outline) { vm.toggleBookmark(sel) }
                                SelIcon(R.drawable.ic_share) { runCatching { ctx.startActivity(Intent.createChooser(vm.files.shareIntent(sel), null)) } }
                                if (sel.size >= 2) SelIcon(R.drawable.ic_merge) { vm.merge(sel); vm.clearSelection() }
                                else if (sel.size == 1) SelIcon(R.drawable.ic_edit) { dialogs.rename = sel[0] }
                                SelIcon(R.drawable.ic_delete) { dialogs.delete = sel }
                            }
                        }
                    }

                    BottomGlassNavigation(
                        backdrop = backdrop, colors = colors,
                        selectedIndex = state.tab.ordinal,
                        onSelect = { menuOpen = false; vm.setTab(Tab.entries[it]) },
                        onSearch = { menuOpen = false; vm.openSearch() },
                    )

                    GlassPopupMenu(
                        visible = menuOpen, backdrop = backdrop, entries = menuEntries, colors = colors,
                        onDismiss = { menuOpen = false },
                        modifier = Modifier.align(Alignment.BottomEnd).padding(end = 22.dp, bottom = navInset + 101.dp + 64.dp + 15.dp),
                        maxHeight = 470, textSizeSp = 19f, iconSizeDp = 24, itemVerticalPaddingDp = 13, iconTextGapDp = 16, tintAlpha = 0.8f,
                    )

                    GlassCircleButton(
                        backdrop, onClick = { menuOpen = !menuOpen }, colors = colors,
                        modifier = Modifier.align(Alignment.BottomEnd).padding(end = 22.dp, bottom = navInset + 101.dp).pressScale(),
                        size = 64, tinted = true,
                    ) { DrawableIcon(R.drawable.ic_add, Color.White, Modifier.size(30.dp).graphicsLayer { rotationZ = plusTurn }) }
                },
            )

            // ---- full screen overlays (viewer, page picker, search) -----------------------------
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
                    )
                    is Overlay.PageSelect -> PageSelectScreen(ov.op, ov.doc, vm) { vm.closeOverlay() }
                    Overlay.Search -> SearchScreen(state, actions, vm::setSort) { vm.closeOverlay() }
                    null -> Box(Modifier.size(0.dp))
                }
            }

            state.busy?.let { BusyOverlay(it, state.busyProgress) }
            HPdfDialogs(state, dialogs, vm)

            SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 100.dp))
        }
    }
}

@Composable
private fun SelIcon(res: Int, onClick: () -> Unit) {
    Box(
        Modifier.size(44.dp).clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { VIcon(res, HColors.Ink) }
}
