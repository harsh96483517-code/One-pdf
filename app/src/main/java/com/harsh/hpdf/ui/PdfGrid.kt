package com.harsh.hpdf.ui

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.harsh.hpdf.R
import com.harsh.hpdf.data.PdfDoc
import com.harsh.hpdf.data.PdfOp

class DocActions(
    val selectionMode: Boolean,
    val onOpen: (PdfDoc) -> Unit,
    val onToggleSelect: (PdfDoc) -> Unit,
    val onBookmark: (PdfDoc) -> Unit,
    val onRename: (PdfDoc) -> Unit,
    val onShare: (PdfDoc) -> Unit,
    val onDelete: (PdfDoc) -> Unit,
    val onInfo: (PdfDoc) -> Unit,
    val onOp: (PdfOp, PdfDoc) -> Unit,
    val onMove: (PdfDoc) -> Unit = {},
    val onTools: (PdfDoc) -> Unit = {},
)

/**
 * Documents as an adaptive grid (2+ columns, depending on width) or as a list.
 * [header] and [empty] scroll together with the content.
 */
@Composable
fun PdfGrid(
    docs: List<PdfDoc>,
    selected: Set<String>,
    actions: DocActions,
    modifier: Modifier = Modifier,
    listView: Boolean = false,
    gridState: LazyGridState = rememberLazyGridState(),
    listState: LazyListState = rememberLazyListState(),
    topPadding: Dp = 0.dp,
    bottomPadding: Dp = 150.dp,
    header: @Composable () -> Unit = {},
    empty: @Composable () -> Unit = {},
) {
    if (listView) {
        LazyColumn(
            state = listState, modifier = modifier,
            contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = topPadding, bottom = bottomPadding),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item { header() }
            if (docs.isEmpty()) item { empty() }
            else items(docs, key = { it.uri }) { doc -> DocRow(doc, doc.uri in selected, actions) }
        }
    } else {
        LazyVerticalGrid(
            columns = GridCells.Adaptive(150.dp),
            state = gridState,
            modifier = modifier,
            contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = topPadding, bottom = bottomPadding),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item(span = { GridItemSpan(maxLineSpan) }) { header() }
            if (docs.isEmpty()) item(span = { GridItemSpan(maxLineSpan) }) { empty() }
            else items(docs, key = { it.uri }) { doc -> DocCard(doc, doc.uri in selected, actions) }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun pressable(actions: DocActions, doc: PdfDoc, content: @Composable (Modifier) -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.97f else 1f, spring(0.6f, Spring.StiffnessMedium), label = "itemPress")
    content(
        Modifier
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .combinedClickable(
                interactionSource = interaction, indication = null,
                onClick = { if (actions.selectionMode) actions.onToggleSelect(doc) else actions.onOpen(doc) },
                onLongClick = { actions.onToggleSelect(doc) },
            )
    )
}

@Composable
private fun BookmarkBadge(modifier: Modifier = Modifier) {
    Box(modifier.size(26.dp).background(HColors.Card.copy(alpha = 0.92f), CircleShape), contentAlignment = Alignment.Center) {
        VIcon(R.drawable.ic_bookmark, HColors.Accent, size = 16)
    }
}

@Composable
private fun DocMenuButton(doc: PdfDoc, actions: DocActions) {
    var menu by remember { mutableStateOf(false) }
    Box {
        Box(
            Modifier.size(32.dp).clip(CircleShape)
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { menu = true },
            contentAlignment = Alignment.Center,
        ) { VIcon(R.drawable.ic_more_vert, HColors.InkSoft, size = 22) }
        PdfOverflowMenu(doc, menu, { menu = false }, actions)
    }
}

@Composable
private fun DocCard(doc: PdfDoc, selected: Boolean, actions: DocActions) {
    pressable(actions, doc) { mod ->
        Column(mod) {
            Box {
                PdfThumbnail(doc, selected)
                if (doc.bookmarked) BookmarkBadge(Modifier.align(Alignment.TopStart).padding(8.dp))
            }
            Spacer(Modifier.height(10.dp))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
                Column(Modifier.weight(1f).padding(start = 2.dp)) {
                    Text(
                        doc.title, fontSize = 15.sp, lineHeight = 19.sp, fontWeight = FontWeight.SemiBold,
                        color = HColors.Ink, maxLines = 2, overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(docMeta(doc), fontSize = 12.sp, lineHeight = 16.sp, color = HColors.InkSoft, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
                DocMenuButton(doc, actions)
            }
        }
    }
}

@Composable
private fun DocRow(doc: PdfDoc, selected: Boolean, actions: DocActions) {
    pressable(actions, doc) { mod ->
        Row(
            mod.fillMaxWidth().clip(RoundedCornerShape(18.dp))
                .background(if (selected) HColors.Accent.copy(alpha = 0.12f) else HColors.PillBg)
                .padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            PdfThumbnail(doc, selected, Modifier.width(54.dp), radius = 10.dp)
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(doc.title, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = HColors.Ink, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.height(3.dp))
                Text(docMeta(doc), fontSize = 13.sp, color = HColors.InkSoft, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            if (doc.bookmarked) {
                VIcon(R.drawable.ic_bookmark, HColors.Accent, size = 20)
                Spacer(Modifier.width(4.dp))
            }
            DocMenuButton(doc, actions)
        }
    }
}
