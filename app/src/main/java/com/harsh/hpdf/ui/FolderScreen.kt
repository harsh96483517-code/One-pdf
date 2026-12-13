package com.harsh.hpdf.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.harsh.hpdf.R
import com.harsh.hpdf.UiState
import com.harsh.hpdf.data.LibraryFolder
import com.harsh.hpdf.data.applySort

/** Folder browsing: list of added folders; tapping one shows its PDFs in the same grid. */
@Composable
fun FolderScreen(
    state: UiState,
    actions: DocActions,
    onAddFolder: () -> Unit,
    onOpenFolder: (String) -> Unit,
    onRefresh: (String) -> Unit,
    onRemove: (String) -> Unit,
    onAddPdf: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val open = state.folders.firstOrNull { it.uri == state.openFolder }
    if (open != null) {
        val docs = state.docs.filter { it.folderUri == open.uri }.applySort(state.sort, state.ascending)
        PdfGrid(
            docs = docs,
            selected = state.selected.toSet(),
            actions = actions,
            modifier = modifier,
            header = {
                Column {
                    LibraryHeader(open.name)
                    Spacer(Modifier.height(30.dp))
                }
            },
            empty = {
                if (state.scanning > 0) Box(Modifier.fillMaxWidth().padding(48.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
                else EmptyState("No PDFs in this folder", "PDFs inside sub-folders are included too.")
            },
        )
        return
    }
    LazyColumn(modifier.fillMaxSize(), contentPadding = PaddingValues(start = 18.dp, end = 18.dp, bottom = 150.dp)) {
        item {
            LibraryHeader("Folders")
            Spacer(Modifier.height(24.dp))
            Row(
                Modifier.clip(RoundedCornerShape(50)).background(HColors.PillBg).clickable { onAddFolder() }.padding(horizontal = 18.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                VIcon(R.drawable.ic_create_new_folder, HColors.Ink, size = 22)
                Spacer(Modifier.width(10.dp))
                Text("Add folder", fontSize = 16.sp, fontWeight = FontWeight.Medium, color = HColors.Ink)
                if (state.scanning > 0) {
                    Spacer(Modifier.width(12.dp))
                    CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                }
            }
            Spacer(Modifier.height(18.dp))
        }
        if (state.folders.isEmpty()) {
            item {
                EmptyState("No folders yet", "Add a folder to browse every PDF inside it.", actionLabel = null)
            }
        }
        items(state.folders, key = { it.uri }) { f ->
            FolderRow(f, state.docs.count { it.folderUri == f.uri }, { onOpenFolder(f.uri) }, { onRefresh(f.uri) }, { onRemove(f.uri) })
        }
    }
}

@Composable
private fun FolderRow(f: LibraryFolder, count: Int, onOpen: () -> Unit, onRefresh: () -> Unit, onRemove: () -> Unit) {
    var menu by remember { mutableStateOf(false) }
    Row(
        Modifier.fillMaxWidth().padding(vertical = 5.dp).clip(RoundedCornerShape(20.dp)).background(HColors.PillBg)
            .clickable { onOpen() }.padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        VIcon(R.drawable.ic_folder, HColors.HeaderBlue, size = 30)
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(f.name, fontSize = 18.sp, fontWeight = FontWeight.Medium, color = HColors.Ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text("$count PDF${if (count == 1) "" else "s"}", fontSize = 14.sp, color = HColors.Ink.copy(alpha = 0.6f))
        }
        Box {
            Box(Modifier.size(36.dp).clickable { menu = true }, contentAlignment = Alignment.Center) { VIcon(R.drawable.ic_more_vert, HColors.Ink) }
            DropdownMenu(menu, { menu = false }) {
                DropdownMenuItem(text = { Text("Refresh") }, leadingIcon = { VIcon(R.drawable.ic_refresh, HColors.Ink, size = 22) }, onClick = { menu = false; onRefresh() })
                DropdownMenuItem(text = { Text("Remove folder") }, leadingIcon = { VIcon(R.drawable.ic_delete, HColors.Ink, size = 22) }, onClick = { menu = false; onRemove() })
            }
        }
    }
}
