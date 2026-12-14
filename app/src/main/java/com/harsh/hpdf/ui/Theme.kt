package com.harsh.hpdf.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import com.harsh.hpdf.pdf.ThumbnailRepository

/** Design tokens. Values switch with [dark]; it is Compose state, so every reader recomposes on change. */
object HColors {
    var dark by mutableStateOf(false)

    val Background get() = if (dark) Color(0xFF0B0B0D) else Color(0xFFFBFBFE)
    val Card get() = if (dark) Color(0xFF16161A) else Color.White
    val Ink get() = if (dark) Color(0xFFF2F2F5) else Color(0xFF16171C)
    val InkSoft get() = Ink.copy(alpha = 0.58f)
    val HeaderBlue get() = if (dark) Color(0xFF9BA7EE) else Color(0xFF424C8A)
    val PillBg get() = if (dark) Color(0xFF1C1C21) else Color(0xFFF2F3F9)
    val PillBorder get() = if (dark) Color(0xFF3A3A42) else Color(0xFFCDCFD9)
    val PillSelected get() = if (dark) Color(0xFF2C2C34) else Color(0xFFDADCE6)
    val ThumbBorder get() = if (dark) Color(0xFF34343C) else Color(0xFFDCDEE6)
    val Accent get() = if (dark) Color(0xFF5B8DEF) else Color(0xFF1C64F2)
    val ViewerBg get() = if (dark) Color(0xFF111114) else Color(0xFFECEDF2)
    val Danger get() = Color(0xFFD94452)
}

val LocalThumbs = staticCompositionLocalOf<ThumbnailRepository> { error("ThumbnailRepository not provided") }

@Composable
fun HPdfTheme(content: @Composable () -> Unit) {
    val dark = isSystemInDarkTheme()
    HColors.dark = dark
    MaterialTheme(
        colorScheme = if (dark) darkColorScheme(
            primary = HColors.Accent, background = HColors.Background, surface = HColors.Card,
            onSurface = HColors.Ink, onBackground = HColors.Ink, surfaceContainer = HColors.Card,
            surfaceContainerHigh = HColors.Card, surfaceContainerHighest = HColors.PillBg,
        ) else lightColorScheme(
            primary = HColors.Accent, background = HColors.Background, surface = Color.White,
            onSurface = HColors.Ink, onBackground = HColors.Ink, surfaceContainer = Color.White,
            surfaceContainerHigh = Color.White, surfaceContainerHighest = HColors.PillBg,
        ),
        content = content,
    )
}
