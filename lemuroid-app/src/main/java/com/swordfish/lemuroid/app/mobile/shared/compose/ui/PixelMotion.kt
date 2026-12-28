package com.swordfish.lemuroid.app.mobile.shared.compose.ui

import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import com.swordfish.lemuroid.app.mobile.feature.main.MainNavigationRoutes
import com.swordfish.lemuroid.app.mobile.feature.main.MainRoute
import com.swordfish.lemuroid.app.shared.ui.CenterCards
import kotlinx.coroutines.delay

/*
 * The Pixel theme's movements (owner's mock, 2026-12-28). All short, and none of them holds up a
 * button press: the choice changes at once, only the drawing catches up.
 */

/** The white bar behind the chosen row: one bar for the list, gliding from row to row. */
internal class PixelBar {
    var index by mutableIntStateOf(-1)

    /** How far (px) the bar still is from its row. */
    val glide = Animatable(0f)
}

@Composable
internal fun rememberPixelBar(
    state: LazyListState,
    selected: Int,
): PixelBar {
    val bar = remember { PixelBar() }
    LaunchedEffect(selected) {
        val rows = state.layoutInfo.visibleItemsInfo
        val from = rows.firstOrNull { it.index == bar.index }
        val to = rows.firstOrNull { it.index == selected }
        // Off screen either way: nothing to glide from.
        bar.glide.snapTo(if (from != null && to != null) from.offset + bar.glide.value - to.offset else 0f)
        bar.index = selected
        bar.glide.animateTo(0f, tween(110, easing = LinearOutSlowInEasing))
    }
    return bar
}

/** Draws [bar] behind the list's rows, following them while the list scrolls. */
internal fun Modifier.pixelBar(
    state: LazyListState,
    bar: PixelBar,
    visible: State<Boolean>,
): Modifier =
    this.clipToBounds().drawBehind {
        if (!visible.value) return@drawBehind
        val layout = state.layoutInfo
        val row = layout.visibleItemsInfo.firstOrNull { it.index == bar.index } ?: return@drawBehind
        val side = 12.dp.toPx()
        val gap = 2.dp.toPx()
        drawRoundRect(
            color = PixelWhite,
            topLeft = Offset(side, row.offset - layout.viewportStartOffset + bar.glide.value + gap),
            size = Size(size.width - side * 2, row.size - gap * 2),
            cornerRadius = CornerRadius(6.dp.toPx()),
        )
    }

/** The favourite heart: pops in when the game becomes a favourite, shrinks away when it stops being one. */
@Composable
internal fun PixelHeartPop(
    gameId: Int,
    favorite: Boolean,
    color: Color,
) {
    val scale = remember(gameId) { Animatable(if (favorite) 1f else 0f) }
    LaunchedEffect(gameId, favorite) {
        if (favorite && scale.value < 1f) {
            scale.animateTo(
                1f,
                keyframes {
                    durationMillis = 300
                    0.5f at 40
                    1.6f at 130
                    1.15f at 220
                },
            )
        } else if (!favorite && scale.value > 0f) {
            scale.animateTo(0f, tween(100))
        }
    }
    val shown by remember(gameId) { androidx.compose.runtime.derivedStateOf { scale.value > 0f } }
    if (!favorite && !shown) return
    Box(
        modifier =
            Modifier.graphicsLayer {
                scaleX = scale.value
                scaleY = scale.value
            },
    ) { PixelHeart(color) }
}

/**
 * The cart going in when a game starts: a small lift, then down out of its place (a share of its
 * height, 1 = gone). It's back in place when you return, or at once when the game can't start
 * and a card says why. [launches] counts the starts.
 */
@Composable
internal fun rememberPixelCartDrop(launches: Int): Animatable<Float, androidx.compose.animation.core.AnimationVector1D> {
    val drop = remember { Animatable(0f) }
    // Starts already played when this screen opens don't replay.
    val seen = remember { intArrayOf(launches) }
    LaunchedEffect(launches) {
        if (launches == seen[0]) {
            drop.snapTo(0f)
            return@LaunchedEffect
        }
        seen[0] = launches
        drop.animateTo(-0.05f, tween(70, easing = LinearOutSlowInEasing))
        drop.animateTo(1.05f, tween(230, easing = FastOutLinearInEasing))
        var waited = 0
        while (waited < 1000 && CenterCards.messages.value == null && CenterCards.choices.value == null) {
            delay(50)
            waited += 50
        }
        drop.animateTo(0f, tween(180, easing = LinearOutSlowInEasing))
    }
    return drop
}

/** Screen changes: Pixel slides the new page a little from the side its tab is on; Lemuroid as before. */
object PixelPages {
    fun enter(
        pixel: Boolean,
        from: String?,
        to: String?,
    ): EnterTransition {
        if (!pixel) return fadeIn(tween(700))
        val step = if (place(to) >= place(from)) 1 else -1
        return fadeIn(tween(140)) + slideInHorizontally(tween(160, easing = LinearOutSlowInEasing)) { step * it / 10 }
    }

    fun exit(pixel: Boolean): ExitTransition = fadeOut(tween(if (pixel) 70 else 700))

    /** Tabs left to right, Settings last; inner pages just after their tab. */
    private fun place(route: String?): Int {
        val page = MainRoute.values().firstOrNull { it.route == route } ?: return 0
        val tab = MainNavigationRoutes.values().indexOfFirst { it.route == page.root }
        return (if (tab < 0) MainNavigationRoutes.values().size else tab) * 2 + (if (page.parent != null) 1 else 0)
    }
}

/**
 * Pixel dissolve: shows the content in square blocks that switch on in a fixed scattered order as
 * [progress] goes 0..1 ([appearing]), or the blocks not switched on yet (the picture it replaces).
 */
internal fun Modifier.pixelDissolve(
    appearing: Boolean,
    progress: () -> Float,
): Modifier =
    drawWithContent {
        val t = progress()
        if (t >= 1f) {
            if (appearing) drawContent()
            return@drawWithContent
        }
        val (block, left, columns, rows) = dissolveGrid(size)
        val path = androidx.compose.ui.graphics.Path()
        for (y in 0 until rows) {
            var x = 0
            while (x < columns) {
                if (dissolveOrder(x, y) >= t) {
                    x++
                    continue
                }
                val first = x
                while (x < columns && dissolveOrder(x, y) < t) x++
                path.addRect(
                    androidx.compose.ui.geometry.Rect(
                        (left + first * block).toFloat(),
                        (y * block).toFloat(),
                        (left + x * block).toFloat(),
                        ((y + 1) * block).toFloat(),
                    ),
                )
            }
        }
        val op = if (appearing) ClipOp.Intersect else ClipOp.Difference
        clipPath(path, op) { this@drawWithContent.drawContent() }
    }

/** Time for every block to switch on. */
internal const val DISSOLVE_MILLIS = 200

/** Where the progress ends: 1 is the last block switched, the rest is its light fading. */
internal const val DISSOLVE_END = 1.7f

private data class DissolveGrid(val block: Int, val left: Int, val columns: Int, val rows: Int)

/**
 * Whole screen pixels, so no seams between blocks. The picture sits in the middle, at most about
 * 1.6 times as wide as high: no blocks beyond that.
 */
private fun dissolveGrid(size: Size): DissolveGrid {
    val block = (minOf(size.width, size.height) / 22f).toInt().coerceAtLeast(4)
    val width = minOf(size.width, size.height * 1.6f)
    return DissolveGrid(
        block = block,
        left = ((size.width - width) / 2f).toInt(),
        columns = (width / block).toInt() + 1,
        rows = (size.height / block).toInt() + 1,
    )
}

/**
 * The light on each block just switched on by [pixelDissolve], fading again, only inside [mask]
 * (drawn like the picture: fitted and centred). Needs its own offscreen layer.
 */
internal fun DrawScope.drawDissolveLight(
    mask: ImageBitmap,
    progress: Float,
) {
    if (progress <= 0f || progress >= DISSOLVE_END) return
    val scale = minOf(size.width / mask.width, size.height / mask.height)
    val area = IntSize((mask.width * scale).toInt(), (mask.height * scale).toInt())
    val at = IntOffset(((size.width - area.width) / 2f).toInt(), ((size.height - area.height) / 2f).toInt())
    val (block, left, columns, rows) = dissolveGrid(size)
    for (y in 0 until rows) {
        for (x in 0 until columns) {
            val age = progress - dissolveOrder(x, y)
            if (age <= 0f) continue
            val alpha = 0.6f * (1f - age / (DISSOLVE_END - 1f))
            if (alpha <= 0f) continue
            drawRect(
                Color(0xFFFFFFFA).copy(alpha = alpha),
                Offset((left + x * block).toFloat(), (y * block).toFloat()),
                Size(block.toFloat(), block.toFloat()),
            )
        }
    }
    // DstIn clears only where it draws: the blocks outside the picture's own box go first.
    clipRect(
        left = at.x.toFloat(),
        top = at.y.toFloat(),
        right = (at.x + area.width).toFloat(),
        bottom = (at.y + area.height).toFloat(),
        clipOp = ClipOp.Difference,
    ) { drawRect(Color.Black, blendMode = BlendMode.Clear) }
    drawImage(mask, dstOffset = at, dstSize = area, blendMode = BlendMode.DstIn)
}

/** When a block switches on, 0..1: scattered, but always the same. */
private fun dissolveOrder(
    x: Int,
    y: Int,
): Float {
    var h = x * 374761393 + y * 668265263
    h = (h xor (h ushr 13)) * 1274126177
    return ((h xor (h ushr 16)) and 0xFFFF) / 65536f
}
