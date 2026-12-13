package com.harsh.hpdf.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.harsh.hpdf.R
import com.harsh.hpdf.UiState
import com.harsh.hpdf.data.SortMode
import com.harsh.hpdf.data.applySort

/** Search by file name + the global sort control (name / date / size, tap again to flip direction). */
@Composable
fun SearchScreen(state: UiState, actions: DocActions, onSort: (SortMode) -> Unit, onClose: () -> Unit) {
    BackHandler(onBack = onClose)
    var query by remember { mutableStateOf("") }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
    val results = remember(state.docs, query, state.sort, state.ascending) {
        val q = query.trim()
        (if (q.isEmpty()) state.docs else state.docs.filter { it.name.contains(q, ignoreCase = true) }).applySort(state.sort, state.ascending)
    }
    Column(Modifier.fillMaxSize().background(HColors.Background).statusBarsPadding().imePadding()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(44.dp).clip(CircleShape).clickable { onClose() }, contentAlignment = Alignment.Center) {
                VIcon(R.drawable.ic_arrow_back, HColors.Ink)
            }
            Spacer(Modifier.width(8.dp))
            Row(
                Modifier.weight(1f).height(48.dp).clip(RoundedCornerShape(24.dp)).background(HColors.PillBg).padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                VIcon(R.drawable.ic_search, HColors.Ink.copy(alpha = 0.6f), size = 22)
                Spacer(Modifier.width(10.dp))
                Box(Modifier.weight(1f)) {
                    if (query.isEmpty()) Text("Search PDFs by name", fontSize = 17.sp, color = HColors.Ink.copy(alpha = 0.45f))
                    BasicTextField(
                        value = query, onValueChange = { query = it }, singleLine = true,
                        textStyle = TextStyle(fontSize = 17.sp, color = HColors.Ink),
                        cursorBrush = SolidColor(HColors.Accent),
                        modifier = Modifier.fillMaxWidth().focusRequester(focus),
                    )
                }
                if (query.isNotEmpty()) {
                    Box(Modifier.size(28.dp).clickable { query = "" }, contentAlignment = Alignment.Center) { VIcon(R.drawable.ic_close, HColors.Ink, size = 20) }
                }
            }
        }
        Row(Modifier.padding(horizontal = 18.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Sort", fontSize = 14.sp, color = HColors.Ink.copy(alpha = 0.6f))
            Spacer(Modifier.width(10.dp))
            SortMode.entries.forEach { m ->
                val on = state.sort == m
                Box(
                    Modifier.padding(end = 8.dp).clip(CircleShape)
                        .background(if (on) HColors.Accent else HColors.PillBg)
                        .clickable { onSort(m) }.padding(horizontal = 14.dp, vertical = 7.dp),
                ) {
                    Text(
                        m.name + if (on) (if (state.ascending) "  ↑" else "  ↓") else "",
                        fontSize = 14.sp, fontWeight = FontWeight.Medium, color = if (on) Color.White else HColors.Ink,
                    )
                }
            }
        }
        PdfGrid(
            docs = results, selected = state.selected.toSet(), actions = actions,
            modifier = Modifier.weight(1f), topPadding = 12.dp, bottomPadding = 40.dp,
            empty = { EmptyState("No results", if (query.isBlank()) "Your library is empty." else "No PDF name contains \"$query\".") },
        )
    }
}
