package com.harsh.hpdf.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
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
import com.harsh.hpdf.pdf.PdfTextIndex
import com.harsh.hpdf.pdf.SessionLoad
import com.harsh.hpdf.pdf.TextHit
import com.harsh.hpdf.pdf.TocItem
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.ceil
import kotlin.math.min
import kotlin.math.roundToInt

enum class ReadMode(val label: String) { Continuous("Scroll"), Single("Page by page"), Horizontal("Swipe sideways") }
enum class FitMode(val label: String) { Width("Fit width"), Page("Fit page") }
enum class ReadTheme(val label: String) { Light("Light"), Dark("Dark"), Sepia("Sepia") }
private enum class Panel { Search, Toc, Settings }

private fun ReadTheme.background(): Color = when (this) {
    ReadTheme.Light -> HColors.ViewerBg
    ReadTheme.Dark -> Color(0xFF0C0C0E)
    ReadTheme.Sepia -> Color(0xFFE6DBBF)
}

private fun ReadTheme.pageBg(): Color = when (this) {
    ReadTheme.Light -> Color.White
    ReadTheme.Dark -> Color(0xFF1A1A1E)
    ReadTheme.Sepia -> Color(0xFFF1E4C3)
}

private fun ReadTheme.filter(): ColorFilter? = when (this) {
    ReadTheme.Light -> null
    ReadTheme.Dark -> ColorFilter.colorMatrix(
        ColorMatrix(floatArrayOf(-0.92f, 0f, 0f, 0f, 235f, 0f, -0.92f, 0f, 0f, 235f, 0f, 0f, -0.92f, 0f, 235f, 0f, 0f, 0f, 1f, 0f))
    )
    ReadTheme.Sepia -> ColorFilter.tint(Color(0xFFF1E4C3), BlendMode.Multiply)
}

@OptIn(FlowPreview::class, ExperimentalMaterial3Api::class)
@Composable
fun PdfViewerScreen(
    doc: PdfDoc, vm: MainViewModel, bookmarked: Boolean,
    onBack: () -> Unit, onInfo: () -> Unit, onPrint: () -> Unit,
) {
    val ctx = LocalContext.current
    val colors = rememberViewThemeColors()
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val prefs = remember { ctx.getSharedPreferences("hpdf_reader", Context.MODE_PRIVATE) }

    var mode by remember { mutableStateOf(ReadMode.entries.getOrElse(prefs.getInt("mode", 0)) { ReadMode.Continuous }) }
    var fit by remember { mutableStateOf(FitMode.entries.getOrElse(prefs.getInt("fit", 0)) { FitMode.Width }) }
    var theme by remember { mutableStateOf(ReadTheme.entries.getOrElse(prefs.getInt("theme", 0)) { ReadTheme.Light }) }

    var password by remember { mutableStateOf(vm.passwordOf(doc.uri)) }
    var load by remember { mutableStateOf<SessionLoad>(SessionLoad.Loading) }
    var attempt by remember { mutableIntStateOf(0) }

    LaunchedEffect(doc.uri, password, attempt) {
        load = SessionLoad.Loading
        load = withContext(Dispatchers.IO) {
            try { SessionLoad.Ready(PdfRenderSession.open(ctx, Uri.parse(doc.uri), password)) }
            catch (e: PdfLockedException) { SessionLoad.Locked(e.wrongPassword) }
            catch (e: SecurityException) { SessionLoad.Failed(e.message ?: "Access to this file was lost. Add it again.") }
            catch (e: OutOfMemoryError) { SessionLoad.Failed("Not enough memory to open this PDF.") }
            catch (e: Exception) { SessionLoad.Failed(e.message ?: "Could not open this PDF") }
        }
    }
    DisposableEffect(load) { onDispose { (load as? SessionLoad.Ready)?.session?.close() } }
    val textIndex = remember(doc.uri, password) { PdfTextIndex(ctx, Uri.parse(doc.uri), password) }
    DisposableEffect(textIndex) { onDispose { textIndex.close() } }

    val ready = load as? SessionLoad.Ready
    val count = ready?.session?.pageCount ?: 0
    val countState = rememberUpdatedState(count)

    val listState = rememberLazyListState()
    val vPager = rememberPagerState { countState.value }
    val hPager = rememberPagerState { countState.value }
    val hScroll = rememberScrollState()

    var zoom by remember { mutableFloatStateOf(1f) }
    var renderZoom by remember { mutableFloatStateOf(1f) }
    LaunchedEffect(zoom) { delay(300); renderZoom = zoom }
    var controls by remember { mutableStateOf(true) }
    var panel by remember { mutableStateOf<Panel?>(null) }
    var moreMenu by remember { mutableStateOf(false) }
    var pendingJump by remember { mutableStateOf<Int?>(null) }
    var searchQuery by remember { mutableStateOf("") }

    val currentPage by remember {
        derivedStateOf {
            val p = when (mode) {
                ReadMode.Continuous -> centerItem(listState)
                ReadMode.Single -> vPager.currentPage
                ReadMode.Horizontal -> hPager.currentPage
            }
            p.coerceIn(0, (countState.value - 1).coerceAtLeast(0))
        }
    }

    fun goTo(p: Int) {
        val t = p.coerceIn(0, (count - 1).coerceAtLeast(0))
        scope.launch {
            when (mode) {
                ReadMode.Continuous -> listState.scrollToItem(t)
                ReadMode.Single -> vPager.scrollToPage(t)
                ReadMode.Horizontal -> hPager.scrollToPage(t)
            }
        }
    }
    fun changeMode(m: ReadMode) {
        if (m == mode) return
        pendingJump = currentPage
        mode = m
        prefs.edit().putInt("mode", m.ordinal).apply()
    }
    LaunchedEffect(mode, count) { pendingJump?.let { pendingJump = null; if (count > 0) goTo(it) } }

    // Restore the last reading position and fade the controls away once the document is up.
    LaunchedEffect(ready) {
        val s = ready?.session ?: return@LaunchedEffect
        vm.markOpened(doc, s.pageCount)
        val last = vm.lastPageOf(doc.uri) ?: doc.lastPage
        if (last in 1 until s.pageCount) {
            listState.scrollToItem(last); vPager.scrollToPage(last); hPager.scrollToPage(last)
        }
        delay(2500)
        controls = false
    }
    LaunchedEffect(ready) {
        val s = ready?.session ?: return@LaunchedEffect
        snapshotFlow { currentPage }.debounce(400).collect { vm.saveProgress(doc.uri, it, s.pageCount) }
    }

    BackHandler {
        if (panel != null) panel = null else onBack()
    }

    ComposeBackdropHost(
        surface = colors.surface,
        modifier = Modifier.fillMaxSize().background(theme.background()),
        background = {
            when (val l = load) {
                is SessionLoad.Ready -> BoxWithConstraints(
                    Modifier.fillMaxSize()
                        .pointerInput(Unit) {
                            detectTapGestures(
                                onTap = { controls = !controls },
                                onDoubleTap = { zoom = if (zoom > 1.05f) 1f else 2.5f },
                            )
                        }
                        .pointerInput(Unit) {
                            awaitEachGesture {
                                awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                                do {
                                    val e = awaitPointerEvent(PointerEventPass.Initial)
                                    if (e.changes.size >= 2) {
                                        val z = e.calculateZoom()
                                        if (z != 1f) { zoom = (zoom * z).coerceIn(1f, 5f); e.changes.forEach { it.consume() } }
                                    }
                                } while (e.changes.any { it.pressed })
                            }
                        }
                ) {
                    val session = l.session
                    val viewportW = maxWidth - 16.dp
                    val top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
                    val bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
                    val pageAreaH = maxHeight - top - bottom - 24.dp
                    val firstAspect by produceState(1.414f, session) { value = runCatching { session.pageAspect(0) }.getOrDefault(1.414f) }
                    fun renderPx(w: Dp): Int =
                        (ceil(with(density) { (w * renderZoom).toPx() } / 200f) * 200f).toInt().coerceIn(400, 3200)

                    when (mode) {
                        ReadMode.Continuous -> LazyColumn(
                            state = listState, modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(top = top + 72.dp, bottom = bottom + 24.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            items(session.pageCount, key = { it }) { index ->
                                val aspect = rememberAspect(session, index, firstAspect)
                                val base = if (fit == FitMode.Width) viewportW else minDp(viewportW, pageAreaH / aspect)
                                val w = base * zoom
                                Box(Modifier.fillMaxWidth().horizontalScroll(hScroll)) {
                                    Box(Modifier.width(maxOf(w, viewportW) + 16.dp), contentAlignment = Alignment.TopCenter) {
                                        PageView(session, index, w, aspect, renderPx(base), theme)
                                    }
                                }
                            }
                        }
                        ReadMode.Single -> VerticalPager(
                            state = vPager, modifier = Modifier.fillMaxSize(), userScrollEnabled = zoom <= 1.01f,
                            key = { it }, beyondViewportPageCount = 1,
                        ) { index ->
                            PagedPage(session, index, viewportW + 16.dp, pageAreaH, top, zoom, firstAspect, theme, ::renderPx)
                        }
                        ReadMode.Horizontal -> HorizontalPager(
                            state = hPager, modifier = Modifier.fillMaxSize(), userScrollEnabled = zoom <= 1.01f,
                            key = { it }, beyondViewportPageCount = 1, pageSpacing = 12.dp,
                        ) { index ->
                            PagedPage(session, index, viewportW + 16.dp, pageAreaH, top, zoom, firstAspect, theme, ::renderPx)
                        }
                    }
                }
                SessionLoad.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
                is SessionLoad.Failed -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    EmptyState(
                        "Can't open this PDF", l.message, actionLabel = "Try again", onAction = { attempt++ },
                        icon = R.drawable.ic_error,
                    )
                }
                is SessionLoad.Locked -> Box(Modifier.fillMaxSize())
            }
        },
        glass = { backdrop ->
            val statusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
            AnimatedVisibility(
                visible = controls || ready == null,
                modifier = Modifier.align(Alignment.TopCenter),
                enter = fadeIn() + slideInVertically { -it / 2 }, exit = fadeOut() + slideOutVertically { -it / 2 },
            ) {
                Row(
                    Modifier.fillMaxWidth().padding(top = statusTop + 8.dp, start = 14.dp, end = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically,
                ) {
                    GlassCircleButton(backdrop, onBack, colors, Modifier.pressScale(), size = 46) {
                        DrawableIcon(R.drawable.ic_arrow_back, colors.onSurface, Modifier.size(24.dp))
                    }
                    GlassPill(backdrop, colors, Modifier.weight(1f).height(46.dp)) {
                        Text(
                            if (count > 0) "${doc.title}  ·  ${currentPage + 1}/$count" else doc.title,
                            fontSize = 14.sp, fontWeight = FontWeight.Medium, color = colors.onSurface, maxLines = 1,
                            overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(horizontal = 16.dp),
                        )
                    }
                    GlassCircleButton(backdrop, { vm.toggleBookmark(listOf(doc)) }, colors, Modifier.pressScale(), size = 46) {
                        DrawableIcon(if (bookmarked) R.drawable.ic_bookmark else R.drawable.ic_bookmark_outline, if (bookmarked) colors.accent else colors.onSurface, Modifier.size(22.dp))
                    }
                    Box {
                        GlassCircleButton(backdrop, { moreMenu = true }, colors, Modifier.pressScale(), size = 46) {
                            DrawableIcon(R.drawable.ic_more_vert, colors.onSurface, Modifier.size(24.dp))
                        }
                        DropdownMenu(moreMenu, { moreMenu = false }, containerColor = HColors.Card) {
                            @Composable
                            fun entry(label: String, icon: Int, onClick: () -> Unit) = DropdownMenuItem(
                                text = { Text(label) }, leadingIcon = { VIcon(icon, HColors.Ink, size = 22) },
                                onClick = { moreMenu = false; onClick() },
                            )
                            entry("Share", R.drawable.ic_share) { runCatching { ctx.startActivity(Intent.createChooser(vm.files.shareIntent(listOf(doc)), null)) } }
                            entry("Print", R.drawable.ic_print) { onPrint() }
                            entry("Copy page text", R.drawable.ic_copy) {
                                scope.launch {
                                    val page = currentPage
                                    val t = runCatching { textIndex.pageText(page) }.getOrDefault("")
                                    if (t.isBlank()) vm.message("Page ${page + 1} has no selectable text")
                                    else {
                                        (ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager)
                                            .setPrimaryClip(ClipData.newPlainText("PDF text", t))
                                        vm.message("Copied text of page ${page + 1}")
                                    }
                                }
                            }
                            entry("Document info", R.drawable.ic_info) { onInfo() }
                        }
                    }
                }
            }

            AnimatedVisibility(
                visible = controls && ready != null,
                modifier = Modifier.align(Alignment.BottomCenter),
                enter = fadeIn() + slideInVertically { it / 2 }, exit = fadeOut() + slideOutVertically { it / 2 },
            ) {
                Box(Modifier.navigationBarsPadding().padding(start = 14.dp, end = 14.dp, bottom = 12.dp)) {
                    GlassPill(backdrop, colors, Modifier.fillMaxWidth(), RoundedCornerShape(30.dp)) {
                        Column(Modifier.padding(horizontal = 12.dp, vertical = 6.dp)) {
                            if (count > 1) {
                                Slider(
                                    value = currentPage.toFloat(), onValueChange = { goTo(it.roundToInt()) },
                                    valueRange = 0f..(count - 1).toFloat(),
                                    colors = SliderDefaults.colors(thumbColor = colors.accent, activeTrackColor = colors.accent),
                                )
                            }
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                                BarButton(R.drawable.ic_search_doc, colors.onSurface) { panel = Panel.Search }
                                BarButton(R.drawable.ic_list, colors.onSurface) { panel = Panel.Toc }
                                BarButton(R.drawable.ic_sliders, colors.onSurface) { panel = Panel.Settings }
                                BarButton(if (theme == ReadTheme.Dark) R.drawable.ic_moon else R.drawable.ic_book, colors.onSurface) {
                                    theme = ReadTheme.entries[(theme.ordinal + 1) % ReadTheme.entries.size]
                                    prefs.edit().putInt("theme", theme.ordinal).apply()
                                }
                            }
                        }
                    }
                }
            }
        },
    )

    // ---- password -------------------------------------------------------------------------
    (load as? SessionLoad.Locked)?.let { locked ->
        var pw by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = onBack,
            title = { Text("Password required") },
            text = {
                OutlinedTextField(
                    pw, { pw = it }, singleLine = true, label = { Text("Password") },
                    isError = locked.wrongPassword, visualTransformation = PasswordVisualTransformation(),
                    supportingText = if (locked.wrongPassword) ({ Text("Wrong password") }) else null,
                )
            },
            confirmButton = { TextButton(onClick = { vm.setPassword(doc.uri, pw); password = pw }, enabled = pw.isNotEmpty()) { Text("Unlock") } },
            dismissButton = { TextButton(onClick = onBack) { Text("Cancel") } },
        )
    }

    // ---- panels ---------------------------------------------------------------------------
    panel?.let { p ->
        ModalBottomSheet(
            onDismissRequest = { panel = null },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = p != Panel.Settings),
            containerColor = HColors.Background,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        ) {
            Column(Modifier.navigationBarsPadding().padding(horizontal = 18.dp).padding(bottom = 16.dp)) {
                when (p) {
                    Panel.Search -> SearchPanel(
                        query = searchQuery, onQuery = { searchQuery = it }, index = textIndex,
                        onPick = { page -> panel = null; controls = false; goTo(page) },
                    )
                    Panel.Toc -> TocPanel(textIndex) { page -> panel = null; controls = false; goTo(page) }
                    Panel.Settings -> {
                        Text("Reading", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = HColors.Ink)
                        Spacer(Modifier.height(14.dp))
                        SettingLabel("Page layout")
                        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            ReadMode.entries.forEach { m -> HChip(m.label, mode == m, { changeMode(m) }) }
                        }
                        Spacer(Modifier.height(14.dp))
                        SettingLabel(if (mode == ReadMode.Continuous) "Fit" else "Fit (paged modes always fit the whole page)")
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FitMode.entries.forEach { f ->
                                HChip(f.label, fit == f, { fit = f; prefs.edit().putInt("fit", f.ordinal).apply() })
                            }
                        }
                        Spacer(Modifier.height(14.dp))
                        SettingLabel("Theme")
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            ReadTheme.entries.forEach { t ->
                                HChip(t.label, theme == t, { theme = t; prefs.edit().putInt("theme", t.ordinal).apply() })
                            }
                        }
                        Spacer(Modifier.height(14.dp))
                        SettingLabel("Zoom  ·  pinch or double-tap on the page")
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            HChip("Reset zoom", zoom <= 1.01f, { zoom = 1f })
                        }
                    }
                }
            }
        }
    }
}

private fun centerItem(state: LazyListState): Int {
    val info = state.layoutInfo
    val center = (info.viewportStartOffset + info.viewportEndOffset) / 2
    return info.visibleItemsInfo.firstOrNull { it.offset <= center && it.offset + it.size >= center }?.index
        ?: state.firstVisibleItemIndex
}

private fun minDp(a: Dp, b: Dp): Dp = if (a < b) a else b

@Composable
private fun rememberAspect(session: PdfRenderSession, index: Int, fallback: Float): Float {
    val a by produceState(session.cachedAspect(index) ?: fallback, session, index) {
        value = runCatching { session.pageAspect(index) }.getOrDefault(value)
    }
    return a
}

@Composable
private fun PagedPage(
    session: PdfRenderSession, index: Int, viewportW: Dp, viewportH: Dp, topInset: Dp,
    zoom: Float, firstAspect: Float, theme: ReadTheme, renderPx: (Dp) -> Int,
) {
    val aspect = rememberAspect(session, index, firstAspect)
    val base = minDp(viewportW - 16.dp, viewportH / aspect)
    val w = base * zoom
    val h = w * aspect
    val zoomed = zoom > 1.01f
    Box(
        Modifier.fillMaxSize()
            .then(if (zoomed) Modifier.horizontalScroll(rememberScrollState()).verticalScroll(rememberScrollState()) else Modifier),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier.size(maxOf(w, viewportW), maxOf(h, viewportH + topInset)).padding(top = topInset),
            contentAlignment = Alignment.Center,
        ) { PageView(session, index, w, aspect, renderPx(base), theme) }
    }
}

@Composable
private fun PageView(session: PdfRenderSession, index: Int, width: Dp, aspect: Float, renderWidthPx: Int, theme: ReadTheme) {
    var bmp by remember(session, index) { mutableStateOf(session.cachedBitmap(index, renderWidthPx)?.asImageBitmap()) }
    var failed by remember(session, index) { mutableStateOf(false) }
    var retry by remember(session, index) { mutableIntStateOf(0) }
    LaunchedEffect(session, index, renderWidthPx, retry) {
        failed = false
        val b = try { session.render(index, renderWidthPx) }
        catch (e: CancellationException) { throw e }
        catch (e: Throwable) { null }
        if (b != null) bmp = b.asImageBitmap() else if (bmp == null) failed = true
    }
    Box(Modifier.width(width).aspectRatio(1f / aspect).background(theme.pageBg())) {
        val shown = bmp
        if (shown != null) {
            Image(shown, null, Modifier.fillMaxSize(), contentScale = ContentScale.FillBounds, filterQuality = FilterQuality.Medium, colorFilter = theme.filter())
        } else if (failed) {
            Column(
                Modifier.fillMaxSize().clickable { retry++ }.padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
            ) {
                Text("Page ${index + 1} could not be drawn", fontSize = 14.sp, color = Color(0xFF666670))
                Text("Tap to retry", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = HColors.Accent)
            }
        } else {
            Box(Modifier.fillMaxSize().padding(top = 40.dp), contentAlignment = Alignment.TopCenter) {
                CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp, color = Color(0xFFB0B2BC))
            }
        }
    }
}

@Composable
private fun BarButton(icon: Int, tint: Color, onClick: () -> Unit) {
    Box(
        Modifier.size(48.dp).pressScale(0.85f).clip(RoundedCornerShape(24.dp)).clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { DrawableIcon(icon, tint, Modifier.size(24.dp)) }
}

@Composable
private fun SettingLabel(text: String) {
    Text(text, fontSize = 13.sp, color = HColors.InkSoft, modifier = Modifier.padding(bottom = 8.dp))
}

@Composable
private fun SearchPanel(query: String, onQuery: (String) -> Unit, index: PdfTextIndex, onPick: (Int) -> Unit) {
    var hits by remember { mutableStateOf<List<TextHit>>(emptyList()) }
    var progress by remember { mutableStateOf<Pair<Int, Int>?>(null) }
    var done by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(query) {
        hits = emptyList(); done = false; error = null
        if (query.trim().length < 2) { progress = null; return@LaunchedEffect }
        delay(350)
        progress = 0 to 1
        try {
            hits = index.search(query) { d, t -> progress = d to t }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            error = "Searching is not available for this file."
        }
        progress = null
        done = true
    }
    Text("Search in PDF", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = HColors.Ink)
    Spacer(Modifier.height(12.dp))
    Row(
        Modifier.fillMaxWidth().height(50.dp).clip(RoundedCornerShape(25.dp)).background(HColors.PillBg).padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        VIcon(R.drawable.ic_search, HColors.InkSoft, size = 20)
        Spacer(Modifier.width(10.dp))
        Box(Modifier.weight(1f)) {
            if (query.isEmpty()) Text("Type at least 2 letters", fontSize = 16.sp, color = HColors.Ink.copy(alpha = 0.4f))
            BasicTextField(
                query, onQuery, singleLine = true, textStyle = TextStyle(fontSize = 16.sp, color = HColors.Ink),
                cursorBrush = SolidColor(HColors.Accent), modifier = Modifier.fillMaxWidth(),
            )
        }
        if (query.isNotEmpty()) Box(Modifier.size(28.dp).clickable { onQuery("") }, contentAlignment = Alignment.Center) { VIcon(R.drawable.ic_close, HColors.Ink, size = 16) }
    }
    Spacer(Modifier.height(10.dp))
    progress?.let { (d, t) -> Text("Searching… page $d of $t", fontSize = 13.sp, color = HColors.InkSoft) }
    error?.let { Text(it, fontSize = 14.sp, color = HColors.Danger) }
    if (done && error == null && hits.isEmpty()) {
        Text("No matches. Scanned PDFs contain pictures of text, which can't be searched.", fontSize = 14.sp, color = HColors.InkSoft)
    }
    LazyColumn(Modifier.heightIn(max = 420.dp)) {
        items(hits) { h ->
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable { onPick(h.page) }.padding(vertical = 10.dp, horizontal = 6.dp)) {
                Text("Page ${h.page + 1}", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = HColors.Accent)
                Text(h.snippet, fontSize = 14.sp, color = HColors.Ink, maxLines = 3, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
private fun TocPanel(index: PdfTextIndex, onPick: (Int) -> Unit) {
    val toc by produceState<List<TocItem>?>(null, index) { value = try { index.toc() } catch (e: Throwable) { emptyList() } }
    Text("Contents", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = HColors.Ink)
    Spacer(Modifier.height(10.dp))
    val list = toc
    when {
        list == null -> Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        list.isEmpty() -> Text("This PDF has no table of contents.", fontSize = 15.sp, color = HColors.InkSoft, modifier = Modifier.padding(vertical = 12.dp))
        else -> LazyColumn(Modifier.heightIn(max = 460.dp)) {
            items(list) { t ->
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable { onPick(t.page) }
                        .padding(start = (6 + 16 * t.level.coerceAtMost(4)).dp, end = 6.dp, top = 11.dp, bottom = 11.dp),
                ) {
                    Text(t.title, fontSize = 15.sp, color = HColors.Ink, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                    Text("${t.page + 1}", fontSize = 14.sp, color = HColors.InkSoft)
                }
            }
        }
    }
}
