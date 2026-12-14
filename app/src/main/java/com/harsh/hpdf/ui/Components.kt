package com.harsh.hpdf.ui

import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.Dp
import com.harsh.hpdf.R
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.Image
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Color
import com.harsh.hpdf.glass.GlassColors
import com.harsh.hpdf.glass.liquidGlass
import com.kyant.backdrop.Backdrop

/** Spring scale-down while a finger is on the element. Observes in the Initial pass, so it never steals clicks. */
fun Modifier.pressScale(scaleTo: Float = 0.92f): Modifier = composed {
    var pressed by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (pressed) scaleTo else 1f,
        animationSpec = spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessMedium),
        label = "pressScale",
    )
    this
        .graphicsLayer { scaleX = scale; scaleY = scale }
        .pointerInput(Unit) {
            awaitEachGesture {
                awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                pressed = true
                do {
                    val e = awaitPointerEvent(PointerEventPass.Initial)
                } while (e.changes.any { it.pressed })
                pressed = false
            }
        }
}

/** A wide glass pill / rounded glass surface built on the kit's liquidGlass(). */
@Composable
fun GlassPill(
    backdrop: Backdrop,
    colors: GlassColors,
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(50),
    tinted: Boolean = false,
    onClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit,
) {
    val click = if (onClick != null)
        Modifier.clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClick)
    else Modifier
    Box(
        modifier
            .let { if (onClick != null) it.pressScale(0.95f) else it }
            .liquidGlass(backdrop, if (tinted) colors.accent else colors.surface, shape, tintAlpha = if (tinted) 0.75f else 0.6f)
            .then(click),
        contentAlignment = Alignment.Center,
        content = content,
    )
}

@Composable
fun VIcon(res: Int, tint: Color, modifier: Modifier = Modifier, size: Int = 24) {
    Image(painterResource(res), null, modifier.size(size.dp), colorFilter = ColorFilter.tint(tint))
}

@Composable
fun EmptyState(
    title: String, subtitle: String, modifier: Modifier = Modifier,
    actionLabel: String? = null, onAction: (() -> Unit)? = null, icon: Int? = null,
) {
    Column(
        modifier.fillMaxWidth().padding(horizontal = 32.dp, vertical = 48.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        if (icon != null) {
            Box(Modifier.size(72.dp).background(HColors.PillBg, CircleShape), contentAlignment = Alignment.Center) {
                VIcon(icon, HColors.InkSoft, size = 32)
            }
            Spacer(Modifier.height(20.dp))
        }
        Text(title, fontSize = 20.sp, fontWeight = FontWeight.SemiBold, color = HColors.Ink, textAlign = TextAlign.Center)
        Spacer(Modifier.height(8.dp))
        Text(subtitle, fontSize = 15.sp, lineHeight = 21.sp, color = HColors.InkSoft, textAlign = TextAlign.Center)
        if (actionLabel != null && onAction != null) {
            Spacer(Modifier.height(22.dp))
            Box(
                Modifier.pressScale(0.95f).clip(RoundedCornerShape(50)).background(HColors.Accent)
                    .clickable(onClick = onAction).padding(horizontal = 26.dp, vertical = 13.dp),
            ) { Text(actionLabel, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = Color.White) }
        }
    }
}

@Composable
fun HChip(label: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Box(
        modifier.pressScale(0.95f).clip(RoundedCornerShape(50))
            .background(if (selected) HColors.Ink else HColors.PillBg)
            .clickable(onClick = onClick).padding(horizontal = 15.dp, vertical = 8.dp),
    ) {
        Text(
            label, fontSize = 14.sp, fontWeight = FontWeight.Medium,
            color = if (selected) HColors.Background else HColors.Ink,
        )
    }
}

/** Two-option segmented control (grid / list). */
@Composable
fun ViewSwitch(list: Boolean, onChange: (Boolean) -> Unit, modifier: Modifier = Modifier) {
    val offset by androidx.compose.animation.core.animateDpAsState(
        if (list) 40.dp else 0.dp, spring(0.8f, Spring.StiffnessMedium), label = "viewSwitch",
    )
    Box(modifier.clip(RoundedCornerShape(50)).background(HColors.PillBg).padding(3.dp)) {
        Box(Modifier.offset(x = offset).size(width = 40.dp, height = 34.dp).clip(RoundedCornerShape(50)).background(HColors.Card))
        Row {
            Box(Modifier.size(width = 40.dp, height = 34.dp).clickable { onChange(false) }, contentAlignment = Alignment.Center) {
                VIcon(R.drawable.ic_grid, if (!list) HColors.Ink else HColors.InkSoft, size = 20)
            }
            Box(Modifier.size(width = 40.dp, height = 34.dp).clickable { onChange(true) }, contentAlignment = Alignment.Center) {
                VIcon(R.drawable.ic_list, if (list) HColors.Ink else HColors.InkSoft, size = 20)
            }
        }
    }
}

/** Loading placeholder: pulsing grey cards. */
@Composable
fun SkeletonGrid(modifier: Modifier = Modifier) {
    val t = androidx.compose.animation.core.rememberInfiniteTransition(label = "skeleton")
    val a by t.animateFloat(
        0.45f, 1f,
        androidx.compose.animation.core.infiniteRepeatable(androidx.compose.animation.core.tween(800), androidx.compose.animation.core.RepeatMode.Reverse),
        label = "skeletonAlpha",
    )
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        repeat(2) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                repeat(2) {
                    Box(
                        Modifier.weight(1f).aspectRatio(0.75f).graphicsLayer { alpha = a }
                            .clip(RoundedCornerShape(18.dp)).background(HColors.PillBg),
                    )
                }
            }
        }
    }
}

fun docMeta(d: com.harsh.hpdf.data.PdfDoc): String {
    val parts = ArrayList<String>()
    if (d.pageCount > 0) parts += "${d.pageCount} ${if (d.pageCount == 1) "page" else "pages"}"
    if (d.size > 0) parts += com.harsh.hpdf.data.formatSize(d.size)
    if (d.lastOpened > 0) parts += "Opened " + android.text.format.DateUtils.getRelativeTimeSpanString(
        d.lastOpened, System.currentTimeMillis(), android.text.format.DateUtils.MINUTE_IN_MILLIS,
    ).toString().replaceFirstChar { it.lowercase() }
    return if (parts.isEmpty()) "PDF" else parts.joinToString(" · ")
}
