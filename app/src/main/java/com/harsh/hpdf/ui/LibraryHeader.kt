package com.harsh.hpdf.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Spaced uppercase "H PDF" over a large serif title, 18dp from the left edge like the reference. */
@Composable
fun LibraryHeader(title: String, modifier: Modifier = Modifier) {
    Column(modifier.statusBarsPadding().padding(top = 25.dp)) {
        Text(
            "H PDF",
            fontSize = 18.sp,
            lineHeight = 22.sp,
            fontWeight = FontWeight.ExtraBold,
            letterSpacing = 6.sp,
            color = HColors.HeaderBlue,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            title,
            fontFamily = FontFamily.Serif,
            fontSize = 38.sp,
            lineHeight = 46.sp,
            fontWeight = FontWeight.Normal,
            color = HColors.Ink,
        )
    }
}
