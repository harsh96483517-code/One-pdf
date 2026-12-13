package com.harsh.hpdf.ui

import android.net.Uri
import android.util.LruCache
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.harsh.hpdf.MainViewModel
import com.harsh.hpdf.R
import com.harsh.hpdf.data.PdfDoc
import com.harsh.hpdf.data.PdfOp
import com.harsh.hpdf.glass.ComposeBackdropHost
import com.harsh.hpdf.glass.DrawableIcon
import com.harsh.hpdf.glass.GlassCircleButton
import com.harsh.hpdf.glass.rememberViewThemeColors
import com.harsh.hpdf.pdf.PdfLockedException
import com.harsh.hpdf.pdf.PdfRenderSession
import com.harsh.hpdf.pdf.SessionLoad
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Page picker used by Extract pages, Delete pages, Export as PNG and Export as JPEG. */
@Composable
fun PageSelectScreen(op: PdfOp, doc: PdfDoc, vm: MainViewModel, onBack: () -> Unit) {
    BackHandler(onBack = onBack)
    val ctx = LocalContext.current
    val colors = rememberViewThemeColors()
    var load by remember { mutableStateOf<SessionLoad>(SessionLoad.Loading) }
    LaunchedEffect(doc.uri) {
        load = withContext(Dispatchers.IO) {
            try { SessionLoad.Ready(PdfRenderSession.open(ctx, Uri.parse(doc.uri), vm.passwordOf(doc.uri))) }
            catch (e: PdfLockedException) { SessionLoad.Locked(e.wrongPassword) }
            catch (e: Exception) { SessionLoad.Failed(e.message ?: "Could not open this PDF") }
        }
    }
    DisposableEffect(load) { onDispose { (load as? SessionLoad.Ready)?.session?.close() } }

    val ready = load as? SessionLoad.Ready
    val count = ready?.session?.pageCount ?: 0
    var selected by remember { mutableStateOf<Set<Int>>(emptySet()) }
    val isExport = op == PdfOp.ExportPng || op == PdfOp.ExportJpeg
    LaunchedEffect(count) { if (isExport && count > 0) selected = (0 until count).toSet() }
    var confirmDelete by remember { mutableStateOf(false) }
    val cache = remember { LruCache<Int, android.graphics.Bitmap>(48) }

    val title = when (op) {
        PdfOp.Extract -> "Extract pages"
        PdfOp.DeletePages -> "Delete pages"
        PdfOp.ExportPng -> "Export as PNG"
        PdfOp.ExportJpeg -> "Export as JPEG"
        else -> "Select pages"
    }
    val n = selected.size
    val confirmLabel = when (op) {
        PdfOp.Extract -> "Extract $n page${if (n == 1) "" else "s"}"
        PdfOp.DeletePages -> "Delete $n page${if (n == 1) "" else "s"}"
        PdfOp.ExportPng -> "Export $n as PNG"
        PdfOp.ExportJpeg -> "Export $n as JPEG"
        else -> "Continue"
    }
    fun run() {
        val pages = selected.sorted()
        when (op) {
            PdfOp.Extract -> vm.extract(doc, pages)
            PdfOp.DeletePages -> vm.deletePages(doc, pages)
            PdfOp.ExportPng -> vm.exportPages(doc, pages, true)
            PdfOp.ExportJpeg -> vm.exportPages(doc, pages, false)
            else -> {}
        }
    }

    ComposeBackdropHost(
        surface = colors.surface,
        modifier = Modifier.fillMaxSize().background(HColors.Background),
        background = {
            when (val l = load) {
                is SessionLoad.Ready -> LazyVerticalGrid(
                    columns = GridCells.Fixed(3),
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        start = 16.dp, end = 16.dp,
                        top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding() + 80.dp,
                        bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() + 110.dp,
                    ),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    items((0 until l.session.pageCount).toList(), key = { it }) { index ->
                        PageCell(l.session, cache, index, index in selected) {
                            selected = if (index in selected) selected - index else selected + index
                        }
                    }
                }
                SessionLoad.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
                is SessionLoad.Failed -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { EmptyState("Can't open this PDF", l.message) }
                is SessionLoad.Locked -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    EmptyState("Password protected", "Open the file in the viewer and unlock it first, then try again.")
                }
            }
        },
        glass = { backdrop ->
            Row(
                Modifier.align(Alignment.TopCenter).fillMaxWidth()
                    .padding(top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding() + 8.dp, start = 14.dp, end = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                GlassCircleButton(backdrop, onBack, colors, Modifier.pressScale(), size = 48) {
                    DrawableIcon(R.drawable.ic_arrow_back, colors.onSurface, Modifier.size(24.dp))
                }
                GlassPill(backdrop, colors, Modifier.weight(1f).height(48.dp)) {
                    Text("$title  ·  $n/$count", fontSize = 15.sp, fontWeight = FontWeight.Medium, color = HColors.Ink)
                }
                GlassPill(backdrop, colors, Modifier.height(48.dp), onClick = {
                    selected = if (n == count) emptySet() else (0 until count).toSet()
                }) {
                    Text(if (n == count && count > 0) "None" else "All", fontSize = 15.sp, fontWeight = FontWeight.Medium, color = HColors.Ink, modifier = Modifier.padding(horizontal = 18.dp))
                }
            }
            GlassPill(
                backdrop, colors,
                Modifier.align(Alignment.BottomCenter)
                    .padding(bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() + 20.dp)
                    .height(58.dp).width(270.dp),
                tinted = n > 0,
                onClick = {
                    when {
                        n == 0 -> vm.message("Select at least one page")
                        op == PdfOp.DeletePages && n >= count -> vm.message("You can't delete every page")
                        op == PdfOp.DeletePages -> confirmDelete = true
                        else -> run()
                    }
                },
            ) { Text(confirmLabel, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = if (n > 0) Color.White else HColors.Ink) }
        },
    )

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Delete $n page${if (n == 1) "" else "s"}?") },
            text = { Text("A new PDF without these pages is saved to Downloads/H PDF. Your original file is not changed.") },
            confirmButton = { TextButton(onClick = { confirmDelete = false; run() }) { Text("Delete pages") } },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun PageCell(session: PdfRenderSession, cache: LruCache<Int, android.graphics.Bitmap>, index: Int, selected: Boolean, onToggle: () -> Unit) {
    val bmp by produceState<ImageBitmap?>(cache.get(index)?.asImageBitmap(), session, index) {
        if (value == null) {
            val b = session.render(index, 360)
            if (b != null) { cache.put(index, b); value = b.asImageBitmap() }
        }
    }
    val shape = RoundedCornerShape(12.dp)
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier.fillMaxWidth().aspectRatio(0.72f).clip(shape).background(Color.White)
                .border(if (selected) 3.dp else 1.dp, if (selected) HColors.Accent else HColors.ThumbBorder, shape)
                .clickable { onToggle() },
            contentAlignment = Alignment.Center,
        ) {
            bmp?.let { Image(it, null, Modifier.fillMaxSize(), contentScale = ContentScale.Fit) }
            if (selected) {
                Box(Modifier.align(Alignment.TopEnd).padding(6.dp).size(24.dp).background(Color.White, CircleShape), contentAlignment = Alignment.Center) {
                    VIcon(R.drawable.ic_check_circle, HColors.Accent, size = 24)
                }
            }
        }
        Text("${index + 1}", fontSize = 13.sp, color = HColors.Ink.copy(alpha = 0.7f), modifier = Modifier.padding(top = 4.dp))
    }
}
