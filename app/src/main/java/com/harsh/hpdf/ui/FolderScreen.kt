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
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.harsh.hpdf.R
import com.harsh.hpdf.UiState
import com.harsh.hpdf.data.LibraryFolder
import com.harsh.hpdf.data.SortMode
import com.harsh.hpdf.data.applySort

/** Folder browsing: imported (storage) folders and folders created inside the app. */
@Composable
fun FolderScreen(
    state: UiState,
    actions: DocActions,
    onImportFolder: () -> Unit,
    onCreateFolder: () -> Unit,
    onOpenFolder: (String?) -> Unit,
    onRefresh: (String) -> Unit,
    onRename: (LibraryFolder) -> Unit,
    onRemove: (String) -> Unit,
    onSort: (SortMode) -> Unit,
    onListView: (Boolean) -> Unit,
    bottomPadding: Dp,
    modifier: Modifier = Modifier,
) {
    val open = state.folders.firstOrNull { it.uri == state.openFolder }
    if (open != null) {
        val docs = state.docs.filter { it.folderUri == open.uri }.applySort(state.sort, state.ascending)
        PdfGrid(
            docs = docs, selected = state.selected.toSet(), actions = actions, modifier = modifier,
            listView = state.listView, bottomPadding = bottomPadding,
            header = {
                Column {
                    LibraryHeader(
                        open.name,
                        subtitle = "${docs.size} PDF${if (docs.size == 1) "" else "s"}" + if (open.isVirtual) " · created in H PDF" else "",
                        trailing = { ViewSwitch(state.listView, onListView) },
                    )
                    Spacer(Modifier.height(14.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Row(
                            Modifier.clip(RoundedCornerShape(50)).background(HColors.PillBg).clickable { onOpenFolder(null) }.padding(horizontal = 14.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            VIcon(R.drawable.ic_arrow_back, HColors.Ink, size = 18)
                            Spacer(Modifier.width(6.dp))
                            Text("Folders", fontSize = 14.sp, fontWeight = FontWeight.Medium, color = HColors.Ink)
                        }
                        Spacer(Modifier.width(8.dp))
                        SortMode.entries.forEach { m ->
                            val on = state.sort == m
                            HChip(m.name + if (on) (if (state.ascending) " ↑" else " ↓") else "", on, { onSort(m) }, Modifier.padding(end = 6.dp))
                        }
                    }
                    Spacer(Modifier.height(16.dp))
                }
            },
            empty = {
                if (state.scanning > 0) Box(Modifier.fillMaxWidth().padding(48.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
                else if (open.isVirtual) EmptyState("This folder is empty", "Open a PDF's menu and choose Move to folder.", icon = R.drawable.ic_folder_outline)
                else EmptyState("No PDFs in this folder", "PDFs inside sub-folders are included too.", icon = R.drawable.ic_folder_outline)
            },
        )
        return
    }
    LazyColumn(modifier.fillMaxSize(), contentPadding = PaddingValues(start = 18.dp, end = 18.dp, bottom = bottomPadding)) {
        item {
            LibraryHeader("Folders", subtitle = "${state.folders.size} ${if (state.folders.size == 1) "folder" else "folders"}")
            Spacer(Modifier.height(18.dp))
            Row {
                ActionPill(R.drawable.ic_create_new_folder, "New folder", onCreateFolder)
                Spacer(Modifier.width(10.dp))
                ActionPill(R.drawable.ic_folder_outline, "Import folder", onImportFolder)
                if (state.scanning > 0) {
                    Spacer(Modifier.width(12.dp))
                    CircularProgressIndicator(Modifier.size(20.dp).align(Alignment.CenterVertically), strokeWidth = 2.dp)
                }
            }
            Spacer(Modifier.height(18.dp))
        }
        if (state.folders.isEmpty()) {
            item {
                EmptyState(
                    "No folders yet",
                    "Create a folder to organise PDFs, or import a folder from your storage to browse everything inside it.",
                    actionLabel = "New folder", onAction = onCreateFolder, icon = R.drawable.ic_folder_outline,
                )
            }
        }
        items(state.folders, key = { it.uri }) { f ->
            FolderRow(
                f, state.docs.count { it.folderUri == f.uri },
                { onOpenFolder(f.uri) }, { onRefresh(f.uri) }, { onRename(f) }, { onRemove(f.uri) },
            )
        }
    }
}

@Composable
private fun ActionPill(icon: Int, label: String, onClick: () -> Unit) {
    Row(
        Modifier.pressScale(0.95f).clip(RoundedCornerShape(50)).background(HColors.PillBg).clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        VIcon(icon, HColors.Ink, size = 20)
        Spacer(Modifier.width(8.dp))
        Text(label, fontSize = 15.sp, fontWeight = FontWeight.Medium, color = HColors.Ink)
    }
}

@Composable
private fun FolderRow(f: LibraryFolder, count: Int, onOpen: () -> Unit, onRefresh: () -> Unit, onRename: () -> Unit, onRemove: () -> Unit) {
    var menu by remember { mutableStateOf(false) }
    Row(
        Modifier.fillMaxWidth().padding(vertical = 5.dp).clip(RoundedCornerShape(20.dp)).background(HColors.PillBg)
            .clickable { onOpen() }.padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(44.dp).background(HColors.Accent.copy(alpha = 0.12f), CircleShape), contentAlignment = Alignment.Center) {
            VIcon(R.drawable.ic_folder, HColors.Accent, size = 24)
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(f.name, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = HColors.Ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                "$count PDF${if (count == 1) "" else "s"}" + if (f.isVirtual) " · in H PDF" else " · on storage",
                fontSize = 13.sp, color = HColors.InkSoft,
            )
        }
        Box {
            Box(Modifier.size(36.dp).clickable { menu = true }, contentAlignment = Alignment.Center) { VIcon(R.drawable.ic_more_vert, HColors.Ink) }
            DropdownMenu(menu, { menu = false }, containerColor = HColors.Card) {
                if (!f.isVirtual) DropdownMenuItem(text = { Text("Refresh") }, leadingIcon = { VIcon(R.drawable.ic_refresh, HColors.Ink, size = 22) }, onClick = { menu = false; onRefresh() })
                DropdownMenuItem(text = { Text("Rename") }, leadingIcon = { VIcon(R.drawable.ic_edit, HColors.Ink, size = 22) }, onClick = { menu = false; onRename() })
                DropdownMenuItem(
                    text = { Text(if (f.isVirtual) "Delete folder" else "Remove folder") },
                    leadingIcon = { VIcon(R.drawable.ic_delete, HColors.Danger, size = 22) },
                    onClick = { menu = false; onRemove() },
                )
            }
        }
    }
}
