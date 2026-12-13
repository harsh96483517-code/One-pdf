// Liquid Glass Kit - reusable pieces for a liquid glass UI on Android (Jetpack Compose).
// Built on Kyant0's Backdrop library (Apache-2.0): https://github.com/Kyant0/AndroidLiquidGlass
// Change the package line to your own package.
// H PDF changes (all backward compatible, defaults = original look): GlassTabDock got iconSizeDp/labelSizeSp,
// GlassPopupMenu got textSizeSp/iconSizeDp/itemVerticalPaddingDp/iconTextGapDp/tintAlpha.
// Backdrop library: Apache-2.0, (c) Kyant0 - see NOTICE.md.

package com.harsh.hpdf.glass

import android.view.View
import androidx.annotation.DrawableRes
import androidx.appcompat.content.res.AppCompatResources
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.effects.vibrancy
import kotlin.math.roundToInt

// ---------------------------------------------------------------------------------------------
// 1. Backdrop hosts: glass needs something behind it to bend and blur.
// ---------------------------------------------------------------------------------------------

/** Colors used by the glass pieces. Fill them from your own theme. */
class GlassColors(
    val surface: Color,
    val onSurface: Color,
    val accent: Color,
    val onAccent: Color,
)

/**
 * For apps whose screen is made of normal Views (XML): the [sourceView] is drawn into the backdrop
 * every frame, so the glass follows scrolling. Put this in a ComposeView that overlaps the screen.
 */
@Composable
fun ViewBackdropHost(
    sourceView: View,
    surface: Color,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.(Backdrop) -> Unit,
) {
    val hostView = LocalView.current
    var frame by remember { mutableLongStateOf(0L) }
    LaunchedEffect(sourceView) {
        while (true) withFrameNanos { frame = it }
    }
    val backdrop = rememberLayerBackdrop {
        drawRect(surface)
        drawContent()
    }
    Box(modifier) {
        // Invisible: only records the source view's pixels into the backdrop.
        Box(
            Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = 0.01f }
                .layerBackdrop(backdrop)
                .drawBehind {
                    if (frame < 0L) return@drawBehind
                    drawIntoCanvas { canvas ->
                        val native = canvas.nativeCanvas
                        val mine = IntArray(2)
                        val theirs = IntArray(2)
                        hostView.getLocationInWindow(mine)
                        sourceView.getLocationInWindow(theirs)
                        native.save()
                        native.translate((theirs[0] - mine[0]).toFloat(), (theirs[1] - mine[1]).toFloat())
                        sourceView.draw(native)
                        native.restore()
                    }
                }
        )
        content(backdrop)
    }
}

/** For Compose-only apps: [background] is what the glass bends. [glass] draws on top of it. */
@Composable
fun ComposeBackdropHost(
    surface: Color,
    modifier: Modifier = Modifier,
    background: @Composable BoxScope.() -> Unit,
    glass: @Composable BoxScope.(Backdrop) -> Unit,
) {
    val backdrop = rememberLayerBackdrop {
        drawRect(surface)
        drawContent()
    }
    Box(modifier) {
        Box(Modifier.fillMaxSize().layerBackdrop(backdrop)) { background() }
        glass(backdrop)
    }
}

// ---------------------------------------------------------------------------------------------
// 2. The glass look as one modifier.
// ---------------------------------------------------------------------------------------------

/**
 * Makes this element liquid glass. Lens bending needs Android 13+, older versions get blur only.
 * Tweak [blurDp], [lensHeightDp] and [lensAmountDp] to taste.
 */
fun Modifier.liquidGlass(
    backdrop: Backdrop,
    tint: Color,
    shape: Shape = CircleShape,
    tintAlpha: Float = 0.6f,
    blurDp: Float = 8f,
    lensHeightDp: Float = 16f,
    lensAmountDp: Float = 32f,
    useVibrancy: Boolean = true,
): Modifier = drawBackdrop(
    backdrop = backdrop,
    shape = { shape },
    effects = {
        if (useVibrancy) vibrancy()
        blur(blurDp.dp.toPx())
        lens(lensHeightDp.dp.toPx(), lensAmountDp.dp.toPx())
    },
    onDrawSurface = { drawRect(tint.copy(alpha = tintAlpha)) },
)

// ---------------------------------------------------------------------------------------------
// 3. Ready made pieces.
// ---------------------------------------------------------------------------------------------

/** Draws a normal Android drawable (vector or bitmap) tinted with [tint]. */
@Composable
fun DrawableIcon(@DrawableRes res: Int, tint: Color, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val drawable = remember(res, context) { AppCompatResources.getDrawable(context, res)?.mutate() }
    Canvas(modifier) {
        val icon = drawable ?: return@Canvas
        icon.setTint(tint.toArgb())
        icon.setBounds(0, 0, size.width.toInt(), size.height.toInt())
        drawIntoCanvas { icon.draw(it.nativeCanvas) }
    }
}

/** A round glass button. Set [tint] to color it (for example your accent color for a main button). */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun GlassCircleButton(
    backdrop: Backdrop,
    onClick: () -> Unit,
    colors: GlassColors,
    modifier: Modifier = Modifier,
    size: Int = 64,
    tinted: Boolean = false,
    onLongClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit,
) {
    Box(
        modifier
            .liquidGlass(
                backdrop = backdrop,
                tint = if (tinted) colors.accent else colors.surface,
                tintAlpha = if (tinted) 0.75f else 0.6f,
            )
            .size(size.dp)
            .combinedClickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick,
                onLongClick = onLongClick,
            ),
        contentAlignment = Alignment.Center,
        content = content,
    )
}

class GlassTab(val label: String, @DrawableRes val icon: Int)

/**
 * A pill shaped tab dock. Tap a tab, or drag the glass lens sideways to switch tabs.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun GlassTabDock(
    backdrop: Backdrop,
    tabs: List<GlassTab>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    colors: GlassColors,
    modifier: Modifier = Modifier,
    height: Int = 68,
    iconSizeDp: Int = 24,
    labelSizeSp: Float = 12f,
) {
    Box(
        modifier
            .liquidGlass(backdrop, colors.surface, blurDp = 8f)
            .heightIn(min = height.dp, max = height.dp)
    ) {
        BoxWithConstraints(Modifier.fillMaxSize().padding(5.dp)) {
            val count = tabs.size.coerceAtLeast(1)
            val itemWidth = maxWidth / count
            val density = LocalDensity.current
            val itemWidthPx = with(density) { itemWidth.toPx() }
            val maxOffsetPx = itemWidthPx * (count - 1)

            var dragOffsetPx by remember { mutableStateOf<Float?>(null) }
            val settledX by animateDpAsState(
                targetValue = itemWidth * selectedIndex,
                animationSpec = spring(dampingRatio = 0.7f, stiffness = Spring.StiffnessMediumLow),
                label = "glassTabIndicator",
            )
            val indicatorX = dragOffsetPx?.let { with(density) { it.toDp() } } ?: settledX

            // The sliding glass lens behind the selected tab.
            Box(
                Modifier
                    .offset(x = indicatorX)
                    .width(itemWidth)
                    .fillMaxHeight()
                    .liquidGlass(
                        backdrop = backdrop,
                        tint = colors.onSurface,
                        tintAlpha = 0.14f,
                        blurDp = 0.01f,
                        lensHeightDp = 6f,
                        lensAmountDp = 12f,
                    )
            )

            Row(
                Modifier
                    .fillMaxSize()
                    .pointerInput(count, itemWidthPx, selectedIndex) {
                        detectHorizontalDragGestures(
                            onDragStart = { dragOffsetPx = selectedIndex * itemWidthPx },
                            onDragEnd = { dragOffsetPx = null },
                            onDragCancel = { dragOffsetPx = null },
                            onHorizontalDrag = { change, delta ->
                                change.consume()
                                val next = ((dragOffsetPx ?: (selectedIndex * itemWidthPx)) + delta)
                                    .coerceIn(0f, maxOffsetPx)
                                dragOffsetPx = next
                                val target = (next / itemWidthPx).roundToInt().coerceIn(0, count - 1)
                                if (target != selectedIndex) onSelect(target)
                            },
                        )
                    }
            ) {
                tabs.forEachIndexed { index, tab ->
                    val active = index == selectedIndex
                    val color = if (active) colors.accent else colors.onSurface.copy(alpha = 0.72f)
                    Column(
                        Modifier
                            .width(itemWidth)
                            .fillMaxHeight()
                            .combinedClickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = { onSelect(index) },
                            ),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        DrawableIcon(tab.icon, color, Modifier.size(iconSizeDp.dp))
                        BasicText(
                            text = tab.label,
                            modifier = Modifier.padding(top = 3.dp),
                            maxLines = 1,
                            style = TextStyle(
                                color = color,
                                fontSize = labelSizeSp.sp,
                                fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                                textAlign = TextAlign.Center,
                            ),
                        )
                    }
                }
            }
        }
    }
}

class GlassMenuEntry(val label: String, @DrawableRes val icon: Int, val onClick: () -> Unit)

/**
 * A glass popup menu that grows out of the bottom right corner (put it right above your button)
 * and drops its items in one after another. Control it with [visible].
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun GlassPopupMenu(
    visible: Boolean,
    backdrop: Backdrop,
    entries: List<GlassMenuEntry>,
    colors: GlassColors,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    maxHeight: Int = 470,
    textSizeSp: Float = 15f,
    iconSizeDp: Int = 22,
    itemVerticalPaddingDp: Int = 12,
    iconTextGapDp: Int = 14,
    tintAlpha: Float = 0.66f,
) {
    AnimatedVisibility(
        visible = visible,
        modifier = modifier,
        enter = fadeIn(tween(140)) +
            scaleIn(
                animationSpec = spring(dampingRatio = 0.62f, stiffness = Spring.StiffnessMediumLow),
                initialScale = 0.25f,
                transformOrigin = TransformOrigin(1f, 1f),
            ) +
            expandVertically(
                animationSpec = spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessMediumLow),
                expandFrom = Alignment.Bottom,
            ),
        exit = fadeOut(tween(120)) +
            scaleOut(animationSpec = tween(180), targetScale = 0.4f, transformOrigin = TransformOrigin(1f, 1f)) +
            shrinkVertically(tween(180), shrinkTowards = Alignment.Bottom),
    ) {
        Column(
            Modifier
                .liquidGlass(
                    backdrop = backdrop,
                    tint = colors.surface,
                    shape = RoundedCornerShape(28.dp),
                    tintAlpha = tintAlpha,
                    lensHeightDp = 12f,
                    lensAmountDp = 24f,
                )
                .heightIn(max = maxHeight.dp)
                .verticalScroll(rememberScrollState())
                .padding(vertical = 8.dp)
        ) {
            entries.forEachIndexed { index, entry ->
                val shown = remember { MutableTransitionState(false).apply { targetState = true } }
                AnimatedVisibility(
                    visibleState = shown,
                    enter = fadeIn(tween(200, delayMillis = 60 + index * 32)) +
                        slideInVertically(
                            animationSpec = tween(260, delayMillis = 60 + index * 32),
                            initialOffsetY = { it / 2 },
                        ),
                ) {
                    Row(
                        Modifier
                            .combinedClickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = {
                                    onDismiss()
                                    entry.onClick()
                                },
                            )
                            .padding(horizontal = 20.dp, vertical = itemVerticalPaddingDp.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(iconTextGapDp.dp),
                    ) {
                        DrawableIcon(entry.icon, colors.onSurface, Modifier.size(iconSizeDp.dp))
                        BasicText(
                            text = entry.label,
                            style = TextStyle(color = colors.onSurface, fontSize = textSizeSp.sp, fontWeight = FontWeight.Medium),
                        )
                    }
                }
            }
        }
    }
}

/** Spin and bounce for a "+" button: use as `Modifier.graphicsLayer { rotationZ = turn }`. */
@Composable
fun rememberPlusTurn(open: Boolean): Float {
    val turn by animateFloatAsState(
        targetValue = if (open) 135f else 0f,
        animationSpec = spring(dampingRatio = 0.5f, stiffness = Spring.StiffnessMedium),
        label = "plusTurn",
    )
    return turn
}
