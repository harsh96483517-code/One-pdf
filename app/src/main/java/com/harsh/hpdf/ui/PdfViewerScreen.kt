package com.harsh.hpdf.ui

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.harsh.hpdf.MainViewModel
import com.harsh.hpdf.R
import com.harsh.hpdf.data.PdfDoc
import com.harsh.hpdf.glass.ComposeBackdropHost
import com.harsh.hpdf.glass.DrawableIcon
import com.harsh.hpdf.glass.GlassCircleButton
import com.harsh.hpdf.glass.rememberViewThemeColors
import com.harsh.hpdf.pdf.PdfLockedException
import com.harsh.hpdf.pdf.PdfRenderSession
import com.harsh.hpdf.pdf.SessionLoad
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.withContext
import kotlin.math.ceil

@OptIn(kotlinx.coroutines.FlowPreview::class)
@Composable
fun PdfViewerScreen(doc: PdfDoc, vm: MainViewModel, bookmarked: Boolean, onBack: () -> Unit) {
    BackHandler(onBack = onBack)
    val ctx = LocalContext.current
    val colors = rememberViewThemeColors()
    var password by remember { mutableStateOf(vm.passwordOf(doc.uri)) }
    var load by remember { mutableStateOf<SessionLoad>(SessionLoad.Loading) }

    LaunchedEffect(doc.uri, password) {
        load = SessionLoad.Loading
        load = withContext(Dispatchers.IO) {
            try { SessionLoad.Ready(PdfRenderSession.open(ctx, Uri.parse(doc.uri), password)) }
            catch (e: PdfLockedException) { SessionLoad.Locked(e.wrongPassword) }
            catch (e: SecurityException) { SessionLoad.Failed("Access to this file was lost. Add it again.") }
            catch (e: Exception) { SessionLoad.Failed(e.message ?: "Could not open this PDF") }
        }
    }
    DisposableEffect(load) { onDispose { (load as? SessionLoad.Ready)?.session?.close() } }

    val listState = rememberLazyListState()
    val hScroll = rememberScrollState()
    var zoom by remember { mutableFloatStateOf(1f) }
    var renderZoom by remember { mutableFloatStateOf(1f) }
    LaunchedEffect(zoom) { delay(300); renderZoom = zoom }
    val ready = load as? SessionLoad.Ready
    val count = ready?.session?.pageCount ?: 0

    LaunchedEffect(ready) {
        val s = ready?.session ?: return@LaunchedEffect
        vm.markOpened(doc, s.pageCount)
        if (doc.lastPage in 1 until s.pageCount) listState.scrollToItem(doc.lastPage)
    }
    LaunchedEffect(ready) {
        val s = ready?.session ?: return@LaunchedEffect
        snapshotFlow { listState.firstVisibleItemIndex }.debounce(400).collect { vm.saveProgress(doc.uri, it, s.pageCount) }
    }
    val aspects by produceState<Map<Int, Float>>(emptyMap(), ready) {
        val s = ready?.session ?: return@produceState
        val m = HashMap<Int, Float>()
        for (i in 0 until s.pageCount) {
            m[i] = try { s.pageAspect(i) } catch (e: Exception) { 1.414f }
            if (i % 25 == 24) value = HashMap(m)
        }
        value = m
    }

    ComposeBackdropHost(
        surface = colors.surface,
        modifier = Modifier.fillMaxSize().background(HColors.ViewerBg),
        background = {
            when (val l = load) {
                is SessionLoad.Ready -> BoxWithConstraints(
                    Modifier.fillMaxSize().pointerInput(Unit) {
                        awaitEachGesture {
                            awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                            do {
                                val e = awaitPointerEvent(PointerEventPass.Initial)
                                if (e.changes.size >= 2) {
                                    val z = e.calculateZoom()
                                    if (z != 1f) { zoom = (zoom * z).coerceIn(1f, 4f); e.changes.forEach { it.consume() } }
                                }
                            } while (e.changes.any { it.pressed })
                        }
                    }
                ) {
                    val viewport = maxWidth - 16.dp
                    val density = LocalDensity.current
                    val topPad = WindowInsets.statusBars.asPaddingValues().calculateTopPadding() + 76.dp
                    val botPad = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() + 24.dp
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(top = topPad, bottom = botPad),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        items(l.session.pageCount, key = { it }) { index ->
                            val aspect = aspects[index] ?: 1.414f
                            Box(Modifier.fillMaxWidth().horizontalScroll(hScroll), contentAlignment = Alignment.TopStart) {
                                val pageW = viewport * zoom
                                val widthPx = remember(renderZoom, viewport) {
                                    val raw = with(density) { (viewport * renderZoom).toPx() }
                                    (ceil(raw / 200f) * 200f).toInt().coerceIn(400, 2400)
                                }
                                val bmp by produceState<androidx.compose.ui.graphics.ImageBitmap?>(null, index, widthPx) {
                                    value = l.session.render(index, widthPx)?.asImageBitmap() ?: value
                                }
                                Box(
                                    Modifier.padding(start = 8.dp, end = 8.dp).width(pageW).aspectRatio(1f / aspect).background(Color.White),
                                ) {
                                    bmp?.let { Image(it, null, Modifier.fillMaxSize(), contentScale = ContentScale.FillBounds, filterQuality = FilterQuality.Medium) }
                                }
                            }
                        }
                    }
                }
                SessionLoad.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
                is SessionLoad.Failed -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    EmptyState("Can't open this PDF", l.message)
                }
                is SessionLoad.Locked -> Box(Modifier.fillMaxSize())
            }
        },
        glass = { backdrop ->
            Row(
                Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .padding(top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding() + 8.dp, start = 14.dp, end = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                GlassCircleButton(backdrop, onBack, colors, Modifier.pressScale(), size = 48) {
                    DrawableIcon(R.drawable.ic_arrow_back, colors.onSurface, Modifier.size(24.dp))
                }
                GlassPill(backdrop, colors, Modifier.weight(1f).height48()) {
                    val page = (listState.firstVisibleItemIndex + 1).coerceAtMost(count.coerceAtLeast(1))
                    Text(
                        if (count > 0) "${doc.title}  ·  $page/$count" else doc.title,
                        fontSize = 15.sp, color = HColors.Ink, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 16.dp),
                    )
                }
                GlassCircleButton(backdrop, { vm.toggleBookmark(listOf(doc)) }, colors, Modifier.pressScale(), size = 48) {
                    DrawableIcon(if (bookmarked) R.drawable.ic_bookmark else R.drawable.ic_bookmark_outline, if (bookmarked) colors.accent else colors.onSurface, Modifier.size(24.dp))
                }
                GlassCircleButton(
                    backdrop,
                    { runCatching { ctx.startActivity(Intent.createChooser(vm.files.shareIntent(listOf(doc)), null)) } },
                    colors, Modifier.pressScale(), size = 48,
                ) { DrawableIcon(R.drawable.ic_share, colors.onSurface, Modifier.size(22.dp)) }
            }
        },
    )

    (load as? SessionLoad.Locked)?.let { locked ->
        var pw by remember { mutableStateOf("") }
        val canUnlock = android.os.Build.VERSION.SDK_INT >= 35
        AlertDialog(
            onDismissRequest = onBack,
            title = { Text("Password required") },
            text = {
                if (canUnlock) OutlinedTextField(
                    pw, { pw = it }, singleLine = true, label = { Text("Password") },
                    isError = locked.wrongPassword, visualTransformation = PasswordVisualTransformation(),
                    supportingText = if (locked.wrongPassword) ({ Text("Wrong password") }) else null,
                ) else Text("This PDF is password protected. Previewing protected PDFs needs Android 15 or newer.")
            },
            confirmButton = {
                if (canUnlock) TextButton(onClick = { vm.setPassword(doc.uri, pw); password = pw }, enabled = pw.isNotEmpty()) { Text("Unlock") }
                else TextButton(onClick = onBack) { Text("OK") }
            },
            dismissButton = if (canUnlock) ({ TextButton(onClick = onBack) { Text("Cancel") } }) else null,
        )
    }
}

private fun Modifier.height48(): Modifier = this.height(48.dp)
