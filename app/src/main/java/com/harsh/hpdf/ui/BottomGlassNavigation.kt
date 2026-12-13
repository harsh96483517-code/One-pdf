package com.harsh.hpdf.ui

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.harsh.hpdf.R
import com.harsh.hpdf.glass.DrawableIcon
import com.harsh.hpdf.glass.GlassCircleButton
import com.harsh.hpdf.glass.GlassColors
import com.harsh.hpdf.glass.GlassTab
import com.harsh.hpdf.glass.GlassTabDock
import com.kyant.backdrop.Backdrop

/** Floating dock (Recent / Library / Folders) + separate circular Search button, above the gesture area. */
@Composable
fun BoxScope.BottomGlassNavigation(
    backdrop: Backdrop,
    colors: GlassColors,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    onSearch: () -> Unit,
) {
    val tabs = remember {
        listOf(
            GlassTab("Recent", R.drawable.ic_history),
            GlassTab("Library", R.drawable.ic_book),
            GlassTab("Folders", R.drawable.ic_folder),
        )
    }
    Row(
        Modifier
            .align(Alignment.BottomCenter)
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(start = 22.dp, end = 22.dp, bottom = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        GlassTabDock(
            backdrop = backdrop,
            tabs = tabs,
            selectedIndex = selectedIndex,
            onSelect = onSelect,
            colors = colors,
            modifier = Modifier.weight(1f),
            height = 73,
            iconSizeDp = 28,
            labelSizeSp = 16f,
        )
        GlassCircleButton(
            backdrop = backdrop,
            onClick = onSearch,
            colors = colors,
            modifier = Modifier.pressScale().border(1.dp, Color(0x1F000000), CircleShape),
            size = 72,
        ) { DrawableIcon(R.drawable.ic_search, colors.onSurface, Modifier.size(28.dp)) }
    }
}
