package com.harsh.hpdf.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
)

/** 3-column grid: 18dp side margins, 10dp column gaps, header + empty state scroll with the content. */
@Composable
fun PdfGrid(
    docs: List<PdfDoc>,
    selected: Set<String>,
    actions: DocActions,
    modifier: Modifier = Modifier,
    gridState: LazyGridState = rememberLazyGridState(),
    topPadding: Dp = 0.dp,
    bottomPadding: Dp = 150.dp,
    header: @Composable () -> Unit = {},
    empty: @Composable () -> Unit = {},
) {
    LazyVerticalGrid(
        columns = GridCells.Fixed(3),
        state = gridState,
        modifier = modifier,
        contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = topPadding, bottom = bottomPadding),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item(span = { GridItemSpan(maxLineSpan) }) { header() }
        if (docs.isEmpty()) {
            item(span = { GridItemSpan(maxLineSpan) }) { empty() }
        } else {
            items(docs, key = { it.uri }) { doc -> PdfGridItem(doc, doc.uri in selected, actions) }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun PdfGridItem(doc: PdfDoc, selected: Boolean, actions: DocActions) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.96f else 1f, spring(0.6f, Spring.StiffnessMedium), label = "itemPress")
    var menu by remember { mutableStateOf(false) }

    Column(
        Modifier
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .combinedClickable(
                interactionSource = interaction,
                indication = null,
                onClick = { if (actions.selectionMode) actions.onToggleSelect(doc) else actions.onOpen(doc) },
                onLongClick = { actions.onToggleSelect(doc) },
            )
    ) {
        PdfThumbnail(doc, selected)
        Spacer(Modifier.height(14.dp))
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
            Text(
                doc.title,
                modifier = Modifier.weight(1f).padding(start = 2.dp),
                fontSize = 20.sp,
                lineHeight = 23.sp,
                fontWeight = FontWeight.Medium,
                color = HColors.Ink,
                maxLines = 2,
                minLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Box(Modifier.offset(x = 4.dp)) {
                Box(
                    Modifier.size(28.dp).clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { menu = true },
                    contentAlignment = Alignment.Center,
                ) { VIcon(R.drawable.ic_more_vert, HColors.Ink, size = 24) }
                PdfOverflowMenu(doc, menu, { menu = false }, actions)
            }
        }
        Spacer(Modifier.height(50.dp))
    }
}
