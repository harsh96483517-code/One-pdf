// Example 1: an app built from normal Views (XML). A ComposeView sits on top of the screen
// and draws glass over the RecyclerView / ViewPager / PDFView that scrolls behind it.
//
// activity_main.xml (FrameLayout or CoordinatorLayout):
//   <androidx.recyclerview.widget.RecyclerView android:id="@+id/list" ... />
//   <androidx.compose.ui.platform.ComposeView
//       android:id="@+id/glassBar"
//       android:layout_width="match_parent"
//       android:layout_height="140dp"
//       android:layout_gravity="bottom" />

package com.example.liquidglass

import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.recyclerview.widget.RecyclerView

class ExampleViewActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // setContentView(R.layout.activity_main)
        // val list = findViewById<RecyclerView>(R.id.list)
        // val bar = findViewById<androidx.compose.ui.platform.ComposeView>(R.id.glassBar)
        // bar.setContent {
        //     val colors = rememberViewThemeColors()
        //     var tab by remember { mutableIntStateOf(0) }
        //     ViewBackdropHost(sourceView = list, surface = colors.surface, modifier = Modifier.fillMaxSize()) { backdrop ->
        //         Row(Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(20.dp, 0.dp, 20.dp, 12.dp),
        //             horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        //             GlassTabDock(
        //                 backdrop = backdrop,
        //                 tabs = listOf(GlassTab("Home", R.drawable.ic_home), GlassTab("Search", R.drawable.ic_search)),
        //                 selectedIndex = tab, onSelect = { tab = it }, colors = colors,
        //                 modifier = Modifier.weight(1f),
        //             )
        //             GlassCircleButton(backdrop, onClick = { /* ... */ }, colors = colors) {
        //                 DrawableIcon(R.drawable.ic_search, colors.onSurface, Modifier.size(26.dp))
        //             }
        //         }
        //     }
        // }
    }
}
