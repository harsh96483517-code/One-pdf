package com.harsh.hpdf.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.harsh.hpdf.UiState
import com.harsh.hpdf.data.FilterMode
import com.harsh.hpdf.data.PdfDoc
import com.harsh.hpdf.data.applySort
import com.harsh.hpdf.data.matches

/** Library (with the 6-icon filter pill) and Recent (same grid, no filter) share this screen. */
@Composable
fun LibraryScreen(
    title: String,
    docs: List<PdfDoc>,
    state: UiState,
    showFilter: Boolean,
    onFilter: (FilterMode) -> Unit,
    actions: DocActions,
    onAddPdf: () -> Unit,
    modifier: Modifier = Modifier,
) {
    PdfGrid(
        docs = docs,
        selected = remember(state.selected) { state.selected.toSet() },
        actions = actions,
        modifier = modifier,
        header = {
            Column {
                LibraryHeader(title)
                if (showFilter) {
                    Spacer(Modifier.height(54.dp))
                    FilterToolbar(state.filter, onFilter)
                    Spacer(Modifier.height(22.dp))
                } else {
                    Spacer(Modifier.height(30.dp))
                }
            }
        },
        empty = {
            when {
                state.loading -> Box(Modifier.fillMaxWidth().padding(48.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
                state.docs.isEmpty() -> EmptyState("No PDFs yet", "Tap + and choose Open PDF, or add a folder from the Folders tab.", actionLabel = "Open PDF", onAction = onAddPdf)
                title == "Recent" -> EmptyState("Nothing opened yet", "PDFs you read will show up here.")
                else -> EmptyState("Nothing here", "No PDFs match this filter.")
            }
        },
    )
}

fun libraryDocs(state: UiState): List<PdfDoc> =
    state.docs.filter { it.matches(state.filter) }.applySort(state.sort, state.ascending)

fun recentDocs(state: UiState): List<PdfDoc> =
    state.docs.filter { it.lastOpened > 0 }.sortedByDescending { it.lastOpened }.take(60)
