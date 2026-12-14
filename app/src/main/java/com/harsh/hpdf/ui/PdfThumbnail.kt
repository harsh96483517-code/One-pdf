package com.harsh.hpdf.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import com.harsh.hpdf.R
import com.harsh.hpdf.data.PdfDoc


/** Rounded 3:4 card with a REAL render of page 1 (cached by uri + size + modified date). */
@Composable
fun PdfThumbnail(doc: PdfDoc, selected: Boolean, modifier: Modifier = Modifier, radius: androidx.compose.ui.unit.Dp = 18.dp) {
    val ThumbShape = RoundedCornerShape(radius)
    val repo = LocalThumbs.current
    val state by produceState<ThumbState>(ThumbState.Loading, doc.uri, doc.modified, doc.size) {
        val bmp = repo.load(doc)
        value = if (bmp != null) ThumbState.Ready(bmp.asImageBitmap()) else ThumbState.Failed
    }
    Box(
        modifier
            .aspectRatio(0.75f)
            .shadow(if (HColors.dark) 0.dp else 4.dp, ThumbShape, clip = false, ambientColor = Color(0x1F000000), spotColor = Color(0x2A000000))
            .clip(ThumbShape)
            .background(Color.White)
            .border(1.dp, HColors.ThumbBorder, ThumbShape),
        contentAlignment = Alignment.Center,
    ) {
        when (val s = state) {
            is ThumbState.Ready -> Image(s.bitmap, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop, alignment = Alignment.TopCenter)
            ThumbState.Loading -> CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp, color = HColors.PillBorder)
            ThumbState.Failed -> VIcon(R.drawable.ic_error, HColors.PillBorder, size = 32)
        }
        if (selected) {
            Box(Modifier.fillMaxSize().border(3.dp, HColors.Accent, ThumbShape).background(HColors.Accent.copy(alpha = 0.12f)))
            Box(Modifier.align(Alignment.TopEnd).padding(8.dp).size(26.dp).background(Color.White, CircleShape), contentAlignment = Alignment.Center) {
                VIcon(R.drawable.ic_check_circle, HColors.Accent, size = 26)
            }
        }
    }
}

private sealed interface ThumbState {
    data object Loading : ThumbState
    data object Failed : ThumbState
    class Ready(val bitmap: ImageBitmap) : ThumbState
}
