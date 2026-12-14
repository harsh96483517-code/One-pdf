package com.harsh.hpdf.ui

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.harsh.hpdf.R
import com.harsh.hpdf.UiState
import com.harsh.hpdf.data.LibraryFolder
import com.harsh.hpdf.data.applySort

private enum class SearchScope(val label: String) { All("All"), Recent("Recent"), Bookmarks("Bookmarks"), InFolders("In folders") }

/**
 * Search tab. The field sits at the bottom, just above the dock, and rides on top of the keyboard when it opens.
 * Matches PDF names and folder names; scopes narrow to recent documents, bookmarks or filed documents.
 */
@Composable
fun SearchScreen(
    state: UiState,
    actions: DocActions,
    onQuery: (String) -> Unit,
    onOpenFolder: (String) -> Unit,
    dockReserve: Dp,
    modifier: Modifier = Modifier,
) {
    var scope by remember { mutableStateOf(SearchScope.All) }
    val focus = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }

    val q = state.query.trim()
    val folderName = remember(state.folders) { state.folders.associate { it.uri to it.name } }
    val folderHits = remember(state.folders, q, scope) {
        if (q.isEmpty() || scope == SearchScope.Recent || scope == SearchScope.Bookmarks) emptyList()
        else state.folders.filter { it.name.contains(q, ignoreCase = true) }
    }
    val docHits = remember(state.docs, state.folders, q, scope, state.sort, state.ascending) {
        var l = state.docs
        l = when (scope) {
            SearchScope.All -> l
            SearchScope.Recent -> l.filter { it.lastOpened > 0 }
            SearchScope.Bookmarks -> l.filter { it.bookmarked }
            SearchScope.InFolders -> l.filter { it.folderUri != null }
        }
        if (q.isNotEmpty()) l = l.filter { it.name.contains(q, ignoreCase = true) || folderName[it.folderUri]?.contains(q, ignoreCase = true) == true }
        if (scope == SearchScope.Recent) l.sortedByDescending { it.lastOpened } else l.applySort(state.sort, state.ascending)
    }

    val density = LocalDensity.current
    val imeBottom = with(density) { WindowInsets.ime.getBottom(density).toDp() }
    val fieldBottom by animateDpAsState(
        if (imeBottom > 0.dp) imeBottom + 10.dp else dockReserve,
        spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMedium), label = "searchBottom",
    )

    Column(modifier.fillMaxSize()) {
        PdfGrid(
            docs = docHits, selected = state.selected.toSet(), actions = actions,
            listView = true, modifier = Modifier.weight(1f), bottomPadding = 12.dp,
            header = {
                Column {
                    LibraryHeader(
                        "Search",
                        subtitle = when {
                            q.isEmpty() -> "Names, folders, recents and bookmarks"
                            else -> "${docHits.size + folderHits.size} result${if (docHits.size + folderHits.size == 1) "" else "s"}"
                        },
                    )
                    Spacer(Modifier.height(16.dp))
                    if (folderHits.isNotEmpty()) {
                        Text("Folders", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = HColors.InkSoft)
                        Spacer(Modifier.height(8.dp))
                        folderHits.forEach { f -> FolderHit(f, state.docs.count { it.folderUri == f.uri }) { onOpenFolder(f.uri) } }
                        Spacer(Modifier.height(12.dp))
                        if (docHits.isNotEmpty()) Text("Documents", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = HColors.InkSoft)
                        Spacer(Modifier.height(4.dp))
                    }
                }
            },
            empty = {
                if (folderHits.isEmpty()) EmptyState(
                    if (q.isEmpty()) "Nothing to show" else "No results",
                    when {
                        state.docs.isEmpty() -> "Your library is empty. Add PDFs with the + button."
                        q.isEmpty() -> "No documents in this view yet."
                        else -> "No PDF or folder matches \"$q\"."
                    },
                    icon = R.drawable.ic_search,
                )
            },
        )

        LazyRow(
            Modifier.padding(bottom = 10.dp),
            contentPadding = PaddingValues(horizontal = 18.dp),
            horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp),
        ) {
            items(SearchScope.entries.toList()) { s -> HChip(s.label, scope == s, { scope = s }) }
        }

        Row(
            Modifier.fillMaxWidth().padding(start = 18.dp, end = 18.dp, bottom = fieldBottom)
                .height(54.dp).clip(RoundedCornerShape(27.dp)).background(HColors.Card)
                .border(1.dp, HColors.PillBorder.copy(alpha = 0.7f), RoundedCornerShape(27.dp))
                .padding(horizontal = 18.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            VIcon(R.drawable.ic_search, HColors.InkSoft, size = 22)
            Spacer(Modifier.width(10.dp))
            Box(Modifier.weight(1f)) {
                if (state.query.isEmpty()) Text("Search PDFs and folders", fontSize = 17.sp, color = HColors.Ink.copy(alpha = 0.4f))
                BasicTextField(
                    value = state.query, onValueChange = onQuery, singleLine = true,
                    textStyle = TextStyle(fontSize = 17.sp, color = HColors.Ink),
                    cursorBrush = SolidColor(HColors.Accent),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { focusManager.clearFocus() }),
                    modifier = Modifier.fillMaxWidth().focusRequester(focus),
                )
            }
            if (state.query.isNotEmpty()) {
                Box(
                    Modifier.size(30.dp).clip(CircleShape).background(HColors.PillBg).clickable { onQuery("") },
                    contentAlignment = Alignment.Center,
                ) { VIcon(R.drawable.ic_close, HColors.Ink, size = 16) }
            }
        }
    }
}

@Composable
private fun FolderHit(f: LibraryFolder, count: Int, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 4.dp).clip(RoundedCornerShape(16.dp)).background(HColors.PillBg)
            .clickable(onClick = onClick).padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        VIcon(R.drawable.ic_folder, HColors.Accent, size = 24)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(f.name, fontSize = 16.sp, fontWeight = FontWeight.Medium, color = HColors.Ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text("$count PDF${if (count == 1) "" else "s"}", fontSize = 13.sp, color = HColors.InkSoft)
        }
    }
}
