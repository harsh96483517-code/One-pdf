package com.harsh.hpdf.ui

import androidx.compose.runtime.getValue

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.harsh.hpdf.R
import com.harsh.hpdf.data.FilterMode

private val icons = listOf(
    FilterMode.All to R.drawable.ic_folder,
    FilterMode.Bookmarked to R.drawable.ic_bookmark_outline,
    FilterMode.Opened to R.drawable.ic_book,
    FilterMode.InProgress to R.drawable.ic_pause,
    FilterMode.Finished to R.drawable.ic_check,
    FilterMode.Unread to R.drawable.ic_block,
)

/** Centered pill with six icons: All, Bookmarked, Opened, In progress, Finished, Unread. */
@Composable
fun FilterToolbar(selected: FilterMode, onSelect: (FilterMode) -> Unit, modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        Row(
            Modifier
                .height(48.dp)
                .clip(CircleShape)
                .background(HColors.PillBg)
                .border(1.dp, HColors.PillBorder, CircleShape)
                .padding(horizontal = 3.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            icons.forEach { (mode, res) ->
                val bg by animateColorAsState(if (mode == selected) HColors.PillSelected else Color.Transparent, label = "filterBg")
                Box(
                    Modifier
                        .width(30.5.dp)
                        .fillMaxHeight()
                        .clip(CircleShape)
                        .background(bg)
                        .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onSelect(mode) },
                    contentAlignment = Alignment.Center,
                ) { VIcon(res, HColors.Ink, size = 20) }
            }
        }
    }
}
