package com.harsh.hpdf.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import com.harsh.hpdf.pdf.ThumbnailRepository

object HColors {
    val Background = Color(0xFFFBFBFE)
    val Ink = Color(0xFF16171C)
    val HeaderBlue = Color(0xFF424C8A)
    val PillBg = Color(0xFFF2F3F9)
    val PillBorder = Color(0xFFCDCFD9)
    val PillSelected = Color(0xFFDADCE6)
    val ThumbBorder = Color(0xFFDCDEE6)
    val Accent = Color(0xFF1C64F2)
    val ViewerBg = Color(0xFFECEDF2)
}

val LocalThumbs = staticCompositionLocalOf<ThumbnailRepository> { error("ThumbnailRepository not provided") }

@Composable
fun HPdfTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = lightColorScheme(
            primary = HColors.Accent,
            background = HColors.Background,
            surface = Color.White,
            onSurface = HColors.Ink,
            onBackground = HColors.Ink,
        ),
        content = content,
    )
}
