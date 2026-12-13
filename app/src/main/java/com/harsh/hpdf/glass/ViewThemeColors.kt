// Reads GlassColors from a Material 3 View theme (apps that use XML + MaterialComponents/Material3).
// Needs: implementation 'com.google.android.material:material'

package com.harsh.hpdf.glass

import android.view.View
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import com.google.android.material.color.MaterialColors

@Composable
fun rememberViewThemeColors(): GlassColors {
    val view: View = LocalView.current
    return remember(view.context.resources.configuration) {
        fun attr(id: Int, fallback: Int) = Color(MaterialColors.getColor(view, id, fallback))
        GlassColors(
            surface = attr(com.google.android.material.R.attr.colorSurface, android.graphics.Color.WHITE),
            onSurface = attr(com.google.android.material.R.attr.colorOnSurface, android.graphics.Color.BLACK),
            accent = attr(androidx.appcompat.R.attr.colorPrimary, android.graphics.Color.DKGRAY),
            onAccent = attr(com.google.android.material.R.attr.colorOnPrimary, android.graphics.Color.WHITE),
        )
    }
}
