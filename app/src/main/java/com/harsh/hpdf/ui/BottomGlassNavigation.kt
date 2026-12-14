package com.harsh.hpdf.ui

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.harsh.hpdf.R
import com.harsh.hpdf.glass.DrawableIcon
import com.harsh.hpdf.glass.GlassCircleButton
import com.harsh.hpdf.glass.GlassColors
import com.harsh.hpdf.glass.GlassTab
import com.harsh.hpdf.glass.GlassTabDock
import com.kyant.backdrop.Backdrop

/** Height of the floating dock (without the system gesture inset) plus its bottom gap. Content keeps this clear. */
val DockHeight: Dp = 64.dp
val DockBottomGap: Dp = 12.dp

/**
 * Floating dock: Recent / Library / Folders / Search tabs in one glass capsule, and a separate round + button.
 * Sits above the gesture area. This is the only glass on the main screens apart from the selection bar.
 */
@Composable
fun BoxScope.BottomGlassNavigation(
    backdrop: Backdrop,
    colors: GlassColors,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    onPlus: () -> Unit,
    plusTurn: Float,
) {
    val tabs = remember {
        listOf(
            GlassTab("Recent", R.drawable.ic_history),
            GlassTab("Library", R.drawable.ic_book),
            GlassTab("Folders", R.drawable.ic_folder),
            GlassTab("Search", R.drawable.ic_search),
        )
    }
    Row(
        Modifier
            .align(Alignment.BottomCenter)
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(start = 16.dp, end = 16.dp, bottom = DockBottomGap),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        GlassTabDock(
            backdrop = backdrop, tabs = tabs, selectedIndex = selectedIndex, onSelect = onSelect, colors = colors,
            modifier = Modifier.weight(1f).border(1.dp, Color(0x1A000000), RoundedCornerShape(50)),
            height = DockHeight.value.toInt(), iconSizeDp = 24, labelSizeSp = 11f,
        )
        GlassCircleButton(
            backdrop = backdrop, onClick = onPlus, colors = colors,
            modifier = Modifier.pressScale(0.9f), size = DockHeight.value.toInt(), tinted = true,
        ) { DrawableIcon(R.drawable.ic_add, Color.White, Modifier.size(30.dp).graphicsLayer { rotationZ = plusTurn }) }
    }
}

/** Replaces the dock while documents are selected: bulk bookmark / share / merge / move / delete. */
@Composable
fun BoxScope.SelectionBar(
    backdrop: Backdrop,
    colors: GlassColors,
    count: Int,
    onClear: () -> Unit,
    onBookmark: () -> Unit,
    onShare: () -> Unit,
    onMove: () -> Unit,
    onMerge: (() -> Unit)?,
    onDelete: () -> Unit,
) {
    Box(
        Modifier
            .align(Alignment.BottomCenter)
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(start = 16.dp, end = 16.dp, bottom = DockBottomGap),
    ) {
        GlassPill(backdrop, colors, Modifier.fillMaxWidth().height(DockHeight), RoundedCornerShape(32.dp)) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                SelIcon(R.drawable.ic_close, HColors.Ink, onClear)
                Text("$count selected", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = HColors.Ink, modifier = Modifier.weight(1f).padding(start = 4.dp))
                SelIcon(R.drawable.ic_bookmark_outline, HColors.Ink, onBookmark)
                SelIcon(R.drawable.ic_share, HColors.Ink, onShare)
                SelIcon(R.drawable.ic_move, HColors.Ink, onMove)
                if (onMerge != null) SelIcon(R.drawable.ic_merge, HColors.Ink, onMerge)
                SelIcon(R.drawable.ic_delete, HColors.Danger, onDelete)
            }
        }
    }
}

@Composable
private fun SelIcon(res: Int, tint: Color, onClick: () -> Unit) {
    Box(
        Modifier.size(44.dp).pressScale(0.85f)
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { VIcon(res, tint) }
}
