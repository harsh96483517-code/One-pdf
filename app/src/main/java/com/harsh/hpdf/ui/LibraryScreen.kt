package com.harsh.hpdf.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.harsh.hpdf.R
import com.harsh.hpdf.UiState
import com.harsh.hpdf.data.FilterMode
import com.harsh.hpdf.data.PdfDoc
import com.harsh.hpdf.data.SortMode
import com.harsh.hpdf.data.applySort
import com.harsh.hpdf.data.matches

/** Library (recent strip + filters + grid/list) and Recent (same list, no filters) share this screen. */
@Composable
fun LibraryScreen(
    isRecent: Boolean,
    docs: List<PdfDoc>,
    state: UiState,
    onFilter: (FilterMode) -> Unit,
    onSort: (SortMode) -> Unit,
    onListView: (Boolean) -> Unit,
    onClearHistory: () -> Unit,
    actions: DocActions,
    onAddPdf: () -> Unit,
    bottomPadding: Dp,
    modifier: Modifier = Modifier,
) {
    val recentStrip = remember(state.docs) { state.docs.filter { it.lastOpened > 0 }.sortedByDescending { it.lastOpened }.take(10) }
    PdfGrid(
        docs = docs,
        selected = remember(state.selected) { state.selected.toSet() },
        actions = actions,
        modifier = modifier,
        listView = state.listView,
        bottomPadding = bottomPadding,
        header = {
            Column {
                LibraryHeader(
                    title = if (isRecent) "Recent" else "Library",
                    subtitle = if (state.loading) null else "${state.docs.size} ${if (state.docs.size == 1) "document" else "documents"}",
                    trailing = { ViewSwitch(state.listView, onListView) },
                )
                Spacer(Modifier.height(20.dp))
                if (isRecent) {
                    if (recentStrip.isNotEmpty()) {
                        Text(
                            "Clear history", fontSize = 14.sp, fontWeight = FontWeight.Medium, color = HColors.Accent,
                            modifier = Modifier.clip(RoundedCornerShape(50)).clickable(onClick = onClearHistory).padding(vertical = 6.dp, horizontal = 2.dp),
                        )
                        Spacer(Modifier.height(10.dp))
                    }
                } else {
                    if (state.filter == FilterMode.All && recentStrip.isNotEmpty()) {
                        Text("Recently opened", fontSize = 18.sp, fontWeight = FontWeight.SemiBold, color = HColors.Ink)
                        Spacer(Modifier.height(12.dp))
                        RecentStrip(recentStrip, actions)
                        Spacer(Modifier.height(24.dp))
                        Text("All documents", fontSize = 18.sp, fontWeight = FontWeight.SemiBold, color = HColors.Ink)
                        Spacer(Modifier.height(12.dp))
                    }
                    FilterSortRow(state, onFilter, onSort)
                    Spacer(Modifier.height(16.dp))
                }
            }
        },
        empty = {
            when {
                state.loading -> SkeletonGrid(Modifier.padding(top = 8.dp))
                state.docs.isEmpty() -> EmptyState(
                    "Your library is empty", "Tap + to open a PDF, import several at once, or add a folder.",
                    actionLabel = "Open a PDF", onAction = onAddPdf, icon = R.drawable.ic_description,
                )
                isRecent -> EmptyState("Nothing opened yet", "PDFs you read will show up here.", icon = R.drawable.ic_history)
                else -> EmptyState("No matches", "No PDF fits this filter.", icon = R.drawable.ic_search)
            }
        },
    )
}

@Composable
private fun RecentStrip(docs: List<PdfDoc>, actions: DocActions) {
    LazyRow(
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        contentPadding = PaddingValues(end = 4.dp),
    ) {
        items(docs, key = { it.uri }) { d ->
            Column(
                Modifier.width(112.dp).clip(RoundedCornerShape(16.dp))
                    .clickable { if (actions.selectionMode) actions.onToggleSelect(d) else actions.onOpen(d) },
            ) {
                PdfThumbnail(d, false, radius = 14.dp)
                Spacer(Modifier.height(8.dp))
                Text(d.title, fontSize = 13.sp, lineHeight = 16.sp, fontWeight = FontWeight.Medium, color = HColors.Ink, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
private fun FilterSortRow(state: UiState, onFilter: (FilterMode) -> Unit, onSort: (SortMode) -> Unit) {
    val labels = mapOf(
        FilterMode.All to "All", FilterMode.Bookmarked to "Bookmarks", FilterMode.Opened to "Opened",
        FilterMode.InProgress to "Reading", FilterMode.Finished to "Finished", FilterMode.Unread to "Unread",
    )
    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(FilterMode.entries.toList()) { m -> HChip(labels[m] ?: m.name, state.filter == m, { onFilter(m) }) }
        item { Box(Modifier.width(1.dp).height(30.dp).background(HColors.PillBorder.copy(alpha = 0.6f))) }
        items(SortMode.entries.toList()) { m ->
            val on = state.sort == m
            HChip(m.name + if (on) (if (state.ascending) "  ↑" else "  ↓") else "", on, { onSort(m) })
        }
    }
}

fun libraryDocs(state: UiState): List<PdfDoc> =
    state.docs.filter { it.matches(state.filter) }.applySort(state.sort, state.ascending)

fun recentDocs(state: UiState): List<PdfDoc> =
    state.docs.filter { it.lastOpened > 0 }.sortedByDescending { it.lastOpened }.take(60)
