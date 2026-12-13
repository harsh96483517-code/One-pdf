// Example 2: a Compose-only app. The background composable is what the glass bends.

package com.example.liquidglass

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

@Composable
fun ExampleScreen(
    colors: GlassColors,
    homeIcon: Int,
    searchIcon: Int,
) {
    var tab by remember { mutableIntStateOf(0) }
    ComposeBackdropHost(
        surface = colors.surface,
        modifier = Modifier.fillMaxSize(),
        background = {
            LazyColumn(Modifier.fillMaxSize()) {
                items((1..40).toList()) { n ->
                    BasicText("Row $n", Modifier.fillMaxWidth().background(Color(0xFF000000 or (n * 0x061830L))).padding(24.dp))
                }
            }
        },
        glass = { backdrop ->
            Row(
                Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(20.dp, 0.dp, 20.dp, 12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                GlassTabDock(
                    backdrop = backdrop,
                    tabs = listOf(GlassTab("Home", homeIcon), GlassTab("Search", searchIcon)),
                    selectedIndex = tab,
                    onSelect = { tab = it },
                    colors = colors,
                    modifier = Modifier.weight(1f),
                )
                GlassCircleButton(backdrop, onClick = { }, colors = colors) {
                    DrawableIcon(searchIcon, colors.onSurface, Modifier.size(26.dp))
                }
            }
        },
    )
}
